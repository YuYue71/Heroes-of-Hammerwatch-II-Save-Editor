package app.hoh2.service;

import app.hoh2.format.HpsSaveCodec;
import java.io.*;
import java.math.BigInteger;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.util.*;
import java.util.regex.*;

/** Keeps profile numbers separate per save directory and never writes game files. */
public final class SaveCatalog {
    public record Source(Path directory,String label,String kind) {}
    public record Selection(byte[] bytes,String fileName,String directory,String label,String kind) {}
    private record Candidate(Path file,String slot,BasicFileAttributes attributes) {}
    private record Group(Source source,String slot,List<Candidate> candidates) {}
    private static final Pattern NAME=Pattern.compile("^(\\d+)(?:_\\d+)?\\.hps$",Pattern.CASE_INSENSITIVE);
    private static final BigInteger MAX_SLOT=new BigInteger("4294967295");
    private final List<Source> sources;
    private final Map<String,Group> groups=new LinkedHashMap<>();
    public SaveCatalog(List<Source> sources) {this.sources=List.copyOf(sources);}
    public static SaveCatalog empty() {return new SaveCatalog(List.of());}
    public static String exportName(String name) {
        Matcher m=NAME.matcher(name);
        if(m.matches()&&new BigInteger(m.group(1)).compareTo(MAX_SLOT)<=0)return new BigInteger(m.group(1))+".hps";
        return "0.hps";
    }
    public synchronized Map<String,Object> scan() {
        groups.clear();List<Map<String,Object>> entries=new ArrayList<>();List<Map<String,Object>> locations=new ArrayList<>();
        for(Source source:sources) {
            Map<String,List<Candidate>> bySlot=new TreeMap<>(Comparator.comparing(BigInteger::new));
            String error="";
            try(var paths=Files.list(source.directory())) {
                for(Path path:paths.toList()) {
                    Matcher matcher=NAME.matcher(path.getFileName().toString());if(!matcher.matches())continue;
                    BigInteger number=new BigInteger(matcher.group(1));if(number.compareTo(MAX_SLOT)>0)continue;
                    BasicFileAttributes a=Files.readAttributes(path,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
                    if(!a.isRegularFile()||a.isSymbolicLink())continue;
                    bySlot.computeIfAbsent(number.toString(),k->new ArrayList<>()).add(new Candidate(path,number.toString(),a));
                }
            }catch(NoSuchFileException e) {continue;}
            catch(IOException|SecurityException e) {error="無法讀取此資料夾.";}
            locations.add(Map.of("directory",source.directory().toString(),"label",source.label(),"error",error));
            for(var pair:bySlot.entrySet()) {
                List<Candidate> candidates=pair.getValue();
                // Equal timestamps use a stable filename tie-break, without guessing save chronology.
                candidates.sort(Comparator.<Candidate,java.nio.file.attribute.FileTime>comparing(c->c.attributes().lastModifiedTime()).reversed()
                    .thenComparing(c->c.file().getFileName().toString()));
                Candidate latest=candidates.get(0);String id=UUID.nameUUIDFromBytes((source.directory()+"|"+pair.getKey()).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
                groups.put(id,new Group(source,pair.getKey(),List.copyOf(candidates)));
                entries.add(Map.of("id",id,"slot",pair.getKey(),"source",source.label(),"kind",source.kind(),"directory",source.directory().toString(),
                    "fileName",latest.file().getFileName().toString(),"modified",latest.attributes().lastModifiedTime().toInstant().toString(),
                    "candidates",candidates.size(),"tied",candidates.size()>1&&latest.attributes().lastModifiedTime().equals(candidates.get(1).attributes().lastModifiedTime())));
            }
        }
        return Map.of("entries",entries,"locations",locations,"scannedAt",Instant.now().toString());
    }
    public synchronized Selection openLatest(String id) throws IOException {
        scan();Group group=groups.get(id);if(group==null)throw new IllegalArgumentException("此存檔已不存在, 請重新掃描.");
        Candidate c=group.candidates().get(0);Path path=c.file();
        if(c.attributes().size()>HpsSaveCodec.MAX_FILE)throw new IllegalArgumentException("存檔超過 32 MB 支援範圍.");
        byte[] bytes;
        try(InputStream input=Files.newInputStream(path,LinkOption.NOFOLLOW_LINKS)) {bytes=input.readNBytes(HpsSaveCodec.MAX_FILE+1);}
        BasicFileAttributes after=Files.readAttributes(path,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
        if(bytes.length>HpsSaveCodec.MAX_FILE || bytes.length!=after.size() || !c.attributes().lastModifiedTime().equals(after.lastModifiedTime())
            || !Objects.equals(c.attributes().fileKey(),after.fileKey()))throw new IllegalArgumentException("讀取時存檔發生變動. 請關閉遊戲並等待同步完成後重試.");
        Source source=group.source();return new Selection(bytes,path.getFileName().toString(),source.directory().toString(),source.label(),source.kind());
    }
    public static SaveCatalog discover(String[] args,Path application) {
        LinkedHashSet<Path> games=new LinkedHashSet<>(),steams=new LinkedHashSet<>();
        for(int i=0;i+1<args.length;i++) {
            if(args[i].equals("--game-dir"))games.add(Path.of(args[i+1]).toAbsolutePath().normalize());
            if(args[i].equals("--steam-dir"))steams.add(Path.of(args[i+1]).toAbsolutePath().normalize());
        }
        for(Path base:List.of(application.toAbsolutePath(),Path.of("").toAbsolutePath())) {
            Path p=Files.isDirectory(base)?base:base.getParent();
            for(int depth=0;p!=null&&depth<12;depth++,p=p.getParent()) {
                if(Files.isRegularFile(p.resolve("res/assets.bin")))games.add(p);
                if(Files.isDirectory(p.resolve("userdata")))steams.add(p);
            }
        }
        for(String variable:List.of("ProgramFiles(x86)","ProgramFiles")) {
            String value=System.getenv(variable);if(value!=null)steams.add(Path.of(value,"Steam"));
        }
        // SteamPath allows a non-default Steam installation without scanning unrelated directories.
        if(System.getProperty("os.name").startsWith("Windows"))try {
            Process process=new ProcessBuilder("reg.exe","query","HKCU\\Software\\Valve\\Steam","/v","SteamPath").redirectErrorStream(true).start();
            if(process.waitFor(2,java.util.concurrent.TimeUnit.SECONDS)) {
                Matcher m=Pattern.compile("SteamPath\\s+REG_SZ\\s+(.+)").matcher(new String(process.getInputStream().readAllBytes(),java.nio.charset.Charset.defaultCharset()));
                if(m.find())steams.add(Path.of(m.group(1).trim()).toAbsolutePath().normalize());
            }else process.destroy();
        }catch(Exception ignored) {}
        for(Path steam:List.copyOf(steams)) {
            games.add(steam.resolve("steamapps/common/Heroes of Hammerwatch 2"));
            Path libraries=steam.resolve("steamapps/libraryfolders.vdf");
            try {
                Matcher m=Pattern.compile("\"path\"\\s+\"([^\"]+)\"").matcher(Files.readString(libraries));
                while(m.find())games.add(Path.of(m.group(1).replace("\\\\","\\")).resolve("steamapps/common/Heroes of Hammerwatch 2"));
            }catch(IOException ignored) {}
        }
        LinkedHashMap<Path,Source> result=new LinkedHashMap<>();
        for(Path game:games)if(Files.isDirectory(game.resolve("saves"))) {
            Path directory=game.resolve("saves").toAbsolutePath().normalize();result.put(directory,new Source(directory,"遊戲本機存檔","local"));
        }
        for(Path steam:steams)try(var accounts=Files.list(steam.resolve("userdata"))) {
            for(Path account:accounts.filter(p->p.getFileName().toString().matches("\\d+")).toList()) {
                Path directory=account.resolve("619820/remote/saves").toAbsolutePath().normalize();
                if(Files.isDirectory(directory))result.put(directory,new Source(directory,"Steam Cloud / 帳號 "+account.getFileName(),"steam"));
            }
        }catch(IOException|SecurityException ignored) {}
        String local=System.getenv("LOCALAPPDATA");
        if(local!=null) {
            Path directory=Path.of(local,"HeroesofHammerwatch2/save_backups").toAbsolutePath().normalize();
            if(Files.isDirectory(directory))result.put(directory,new Source(directory,"遊戲復原備份","recovery"));
        }
        return new SaveCatalog(new ArrayList<>(result.values()));
    }
}
