package app.hoh2.web;

import app.hoh2.format.*;
import app.hoh2.service.EditorService;
import app.hoh2.service.ProgressionEditor;
import app.hoh2.service.SaveCatalog;
import app.hoh2.service.LanguagePreferences;
import com.google.gson.*;
import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;

public final class EditorServer implements AutoCloseable {
    private final HttpServer server;
    private final ExecutorService executor=Executors.newFixedThreadPool(3);
    private final EditorService service;
    private final SaveCatalog catalog;
    private final LanguagePreferences preferences;
    private final Gson gson=new GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create();
    private final String token,origin;
    public EditorServer(EditorService service) throws IOException {
        this(service,SaveCatalog.empty());
    }
    public EditorServer(EditorService service,SaveCatalog catalog) throws IOException {
        this(service,catalog,LanguagePreferences.discover(new String[0]));
    }
    public EditorServer(EditorService service,SaveCatalog catalog,LanguagePreferences preferences) throws IOException {
        this.service=service;
        this.catalog=catalog;
        this.preferences=preferences;
        server=HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"),0),0);
        byte[] secret=new byte[32]; new SecureRandom().nextBytes(secret); token=HexFormat.of().formatHex(secret);
        origin="http://127.0.0.1:"+server.getAddress().getPort();
        server.setExecutor(executor); server.createContext("/",this::handle);
    }
    public URI uri() { return URI.create(origin+"/#"+token); }
    public void start() { server.start(); }
    public void close() { server.stop(0); executor.shutdownNow(); }

    private void handle(HttpExchange request) throws IOException {
        try {
            String path=request.getRequestURI().getPath();
            String host=request.getRequestHeaders().getFirst("Host");
            if(!Objects.equals(host,"127.0.0.1:"+server.getAddress().getPort())) {
                respond(request,403,"text/plain",new byte[0]); return;
            }
            if(path.startsWith("/api/")) {
                String supplied=request.getRequestHeaders().getFirst("X-Editor-Token");
                String from=request.getRequestHeaders().getFirst("Origin");
                if(supplied==null || !MessageDigest.isEqual(token.getBytes(StandardCharsets.US_ASCII),supplied.getBytes(StandardCharsets.UTF_8))
                    || (from!=null && !origin.equals(from))) {
                    json(request,403,Map.of("error","此要求沒有本機工作階段授權.")); return;
                }
                api(request,path); return;
            }
            if(!request.getRequestMethod().equals("GET")) { respond(request,405,"text/plain",new byte[0]); return; }
            String resource=switch(path) {case "/" -> "index.html"; case "/app.js" -> "app.js"; case "/i18n.js" -> "i18n.js"; case "/style.css" -> "style.css"; default -> null;};
            if(resource==null) { respond(request,404,"text/plain",new byte[0]); return; }
            try(InputStream input=getClass().getResourceAsStream("/web/"+resource)) {
                if(input==null) throw new IllegalStateException("缺少 UI 資源.");
                String type=resource.endsWith(".js")?"text/javascript":resource.endsWith(".css")?"text/css":"text/html";
                respond(request,200,type,input.readAllBytes());
            }
        } catch(IllegalArgumentException | IndexOutOfBoundsException | JsonParseException exception) {
            json(request,400,Map.of("error",exception.getMessage()==null?"輸入內容不符.":exception.getMessage()));
        } catch(Exception exception) {
            System.err.println(exception);
            json(request,500,Map.of("error","處理失敗, 原始存檔未被修改."));
        } finally { request.close(); }
    }
    private void api(HttpExchange r,String path) throws IOException {
        if(path.equals("/api/state") && r.getRequestMethod().equals("GET")) { json(r,200,service.state()); return; }
        if(path.equals("/api/preferences") && r.getRequestMethod().equals("GET")) { json(r,200,Map.of("language",preferences.language())); return; }
        if(path.equals("/api/catalog") && r.getRequestMethod().equals("GET")) { json(r,200,catalog.scan()); return; }
        if(!r.getRequestMethod().equals("POST")) { json(r,405,Map.of("error","不支援此操作.")); return; }
        if(path.equals("/api/open")) {
            String name=r.getRequestHeaders().getFirst("X-File-Name");
            if(name!=null) name=URLDecoder.decode(name,StandardCharsets.UTF_8);
            json(r,200,service.open(body(r,HpsSaveCodec.MAX_FILE),name)); return;
        }
        JsonObject data=gson.fromJson(new String(body(r,2*1024*1024),StandardCharsets.UTF_8),JsonObject.class);
        if(data==null || !data.has("revision")) throw new IllegalArgumentException("缺少資料版本.");
        long revision=data.get("revision").getAsLong();
        switch(path) {
            case "/api/language" -> {
                if(!data.has("language"))throw new IllegalArgumentException("Missing interface language.");
                json(r,200,preferences.save(data.get("language").getAsString()));
            }
            case "/api/open-profile" -> {
                if(!data.has("id"))throw new IllegalArgumentException("缺少存檔選擇.");
                synchronized(service) {
                    if(((Number)service.state().get("revision")).longValue()!=revision)throw new IllegalArgumentException("資料版本已變更, 請重試.");
                    json(r,200,service.open(catalog.openLatest(data.get("id").getAsString())));
                }
            }
            case "/api/apply" -> {
                if(!data.has("edits")) throw new IllegalArgumentException("缺少修改內容.");
                EditorService.Edit[] edits=gson.fromJson(data.get("edits"),EditorService.Edit[].class);
                json(r,200,service.apply(revision,edits==null?null:Arrays.asList(edits)));
            }
            case "/api/copy-item" -> json(r,200,service.copyItem(revision,
                gson.fromJson(data.get("source"),ProgressionEditor.ItemRef.class),
                gson.fromJson(data.get("target"),ProgressionEditor.Destination.class),integer(data,"level"),integer(data,"upgrade"),data.has("quality")&&!data.get("quality").isJsonNull()?integer(data,"quality"):null));
            case "/api/mastery" -> json(r,200,service.allocateMastery(revision,integer(data,"block"),data.get("id").getAsString(),integer(data,"level")));
            case "/api/revert" -> {
                List<String> parts=new ArrayList<>(); for(JsonElement part:data.getAsJsonArray("path")) parts.add(part.getAsString());
                json(r,200,service.revert(revision,data.get("block").getAsInt(),parts));
            }
            case "/api/reset" -> json(r,200,service.reset(revision));
            case "/api/export" -> {
                synchronized(service) {
                    byte[] bytes=service.exportHps(revision);
                    String name=(String)service.state().get("exportFileName");
                    r.getResponseHeaders().set("Content-Disposition","attachment; filename="+name);
                    respond(r,200,"application/octet-stream",bytes);
                }
            }
            case "/api/shutdown" -> {
                json(r,200,Map.of("ok",true));
                Thread thread=new Thread(()->{try {Thread.sleep(250);} catch(InterruptedException ignored) {Thread.currentThread().interrupt();} close();},"editor-shutdown");
                thread.start();
            }
            default -> json(r,404,Map.of("error","找不到此操作."));
        }
    }
    private byte[] body(HttpExchange request,int limit) throws IOException {
        byte[] result=request.getRequestBody().readNBytes(limit+1);
        if(result.length>limit) throw new IllegalArgumentException("要求內容過大."); return result;
    }
    private int integer(JsonObject data,String field) {
        if(!data.has(field)||!data.get(field).isJsonPrimitive())throw new IllegalArgumentException("請輸入範圍內的整數.");
        try {return new java.math.BigDecimal(data.get(field).getAsString()).intValueExact();}
        catch(ArithmeticException|NumberFormatException e){throw new IllegalArgumentException("請輸入範圍內的整數.");}
    }
    private void json(HttpExchange request,int status,Object object) throws IOException {
        respond(request,status,"application/json",gson.toJson(object).getBytes(StandardCharsets.UTF_8));
    }
    private void respond(HttpExchange r,int status,String type,byte[] bytes) throws IOException {
        Headers h=r.getResponseHeaders(); h.set("Content-Type",type+"; charset=utf-8");
        h.set("Cache-Control","no-store"); h.set("X-Content-Type-Options","nosniff");
        h.set("Referrer-Policy","no-referrer");
        h.set("Content-Security-Policy","default-src 'self'; script-src 'self'; style-src 'self'; connect-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'");
        r.sendResponseHeaders(status,bytes.length); r.getResponseBody().write(bytes);
    }
}
