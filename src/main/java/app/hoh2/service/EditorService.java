package app.hoh2.service;

import app.hoh2.format.*;
import app.hoh2.model.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

public final class EditorService {
    public record Edit(int block,List<String> path,String value) {}
    private final HpsSaveCodec codec;
    private final LocalGameRules rules;
    private final ProgressionEditor progression=new ProgressionEditor();
    private SaveDocument document;
    private long revision;
    private Map<String,String> source=Map.of("kind","manual","label","手動載入","directory","");
    public EditorService(HpsSaveCodec codec) { this(codec,LocalGameRules.unavailable()); }
    public EditorService(HpsSaveCodec codec,LocalGameRules rules) {this.codec=codec;this.rules=rules;}

    public synchronized Map<String,Object> open(byte[] data,String fileName) {
        SaveDocument parsed=codec.read(data,safeName(fileName));
        document=parsed; revision++;
        source=Map.of("kind","manual","label","手動載入","directory","");
        return state();
    }
    public synchronized Map<String,Object> open(SaveCatalog.Selection selection) {
        open(selection.bytes(),selection.fileName());
        source=Map.of("kind",selection.kind(),"label",selection.label(),"directory",selection.directory());
        return state();
    }
    public synchronized Map<String,Object> state() {
        Map<String,Object> result=new LinkedHashMap<>(); result.put("revision",revision);
        result.put("loaded",document!=null);
        if(document==null) return result;
        result.put("fileName",document.fileName()); result.put("profile",document.profile());
        result.put("exportFileName",SaveCatalog.exportName(document.fileName()));result.put("source",source);
        result.put("version",document.version()); result.put("checksumValid",document.checksumValid());
        result.put("sourceBytes",document.original().length); result.put("changes",document.changeCount());
        result.put("sourceSha256",sha256(document.original()));
        long actualHeroes=document.heroes().stream().filter(h->h.id()!=0).count();
        result.put("heroCount",actualHeroes);
        result.put("initialRecordCount",document.heroes().stream().filter(h->h.id()==0).count());
        result.put("townPresent",document.town().present());
        result.put("savedRunCount",document.heroes().stream().filter(h->h.run().present()).count());
        List<Map<String,Object>> sections=new ArrayList<>();
        sections.add(section(0,"城鎮 / 共用進度","town",0,document.town()));
        for(int i=0;i<document.heroes().size();i++) {
            Hero hero=document.heroes().get(i);
            if(hero.id()==0 && actualHeroes>0) continue;
            if(hero.id()==0) {
                sections.add(section(i+1,"初始角色記錄","initial",hero.id(),hero.data()));
                continue;
            }
            String cls=scalar(hero.data(),"class","unknown"), name=scalar(hero.data(),"name","");
            Map<String,Object> s=section(i+1,name,cls,hero.id(),hero.data());
            s.put("run",Map.of("present",hero.run().present(),"sceneName",hero.run().sceneName(),
                "levelPath",hero.run().levelPath(),"storedBytes",hero.run().storedBytes()));
            s.put("attributePoints",new AttributePointSummary(rules).summarize(hero.data(),document.town()));
            sections.add(s);
        }
        result.put("sections",sections); result.put("changeList",changeList());
        result.put("destinations",progression.destinations(document));
        Set<String> masteryIds=new LinkedHashSet<>();
        MasteryCatalog.entries().forEach(e->masteryIds.add(e.get("id")));
        result.put("masteryCatalog",MasteryCatalog.entries());
        for(Hero hero:document.heroes())if(hero.id()!=0)for(var m:progression.masteries(hero.data()))masteryIds.add((String)m.get("id"));
        result.put("masteryIds",masteryIds);return result;
    }
    private Map<String,Object> section(int index,String name,String cls,long id,SaveBlock block) {
        boolean readOnly=index>0 && id==0;
        List<Map<String,Object>> fields=new ArrayList<>();
        for(SaveBlock.Leaf leaf:block.leaves()) {
            Map<String,Object> f=new LinkedHashMap<>(); f.put("path",leaf.path());
            f.put("kind",leaf.node().kind().name()); f.put("value",leaf.value());
            f.put("editable",leaf.node().kind().editable() && !readOnly); f.put("changed",leaf.changed());
            fields.add(f);
        }
        Map<String,Object> result=new LinkedHashMap<>(); result.put("index",index); result.put("name",name);
        result.put("classId",cls); result.put("id",Long.toUnsignedString(id)); result.put("fields",fields);
        result.put("readOnly",readOnly);
        result.put("items",readOnly?List.of():progression.items(document,index));
        result.put("masteries",readOnly?List.of():progression.masteries(block));
        result.put("donations",index==0?progression.donations(block):List.of());
        Set<List<String>> protectedPaths=new HashSet<>();
        for(var item:progression.items(document,index)) {
            @SuppressWarnings("unchecked") List<String> path=(List<String>)item.get("path");
            ValueNode node=block.root().at(path);
            for(int i=0;i<node.elements().size();i++)if(i!=0&&i!=3&&i!=4) {
                List<String> p=new ArrayList<>(path);p.add(""+i);protectedPaths.add(p);
            }
        }
        for(var m:progression.masteries(block)) {
            @SuppressWarnings("unchecked") List<String> path=(List<String>)m.get("path");int offset=Integer.parseInt(path.get(1))-1;
            protectedPaths.add(List.of("weapon-masteries",""+offset));protectedPaths.add(List.of("weapon-masteries",""+(offset+2)));
        }
        for(var f:fields)if(protectedPaths.contains(f.get("path")))f.put("editable",false);
        return result;
    }
    private String scalar(SaveBlock b,String key,String fallback) {
        if(!b.root().members().containsKey(key)) return fallback;
        return String.valueOf(b.value(List.of(key)));
    }
    public synchronized Map<String,Object> apply(long expectedRevision,List<Edit> edits) {
        checkEditable(expectedRevision);
        if(edits==null || edits.size()>10000) throw new IllegalArgumentException("修改數量異常.");
        // Validate the whole request before touching the session.
        for(Edit edit:edits) {
            if(edit==null || edit.path()==null || edit.value()==null || edit.path().size()>64)
                throw new IllegalArgumentException("修改內容不完整.");
            if(edit.block()>0 && document.heroes().get(edit.block()-1).id()==0)
                throw new IllegalArgumentException("預設角色資料不開放修改.");
            ValueNode node=document.block(edit.block()).root().at(edit.path()); node.encode(node.parseInput(edit.value()));
            progression.validate(document,edit);
        }
        for(Edit edit:edits) document.block(edit.block()).set(edit.path(),edit.value());
        revision++; return state();
    }
    public synchronized Map<String,Object> copyItem(long expectedRevision,ProgressionEditor.ItemRef source,ProgressionEditor.Destination target,int level,int upgrade) {
        return copyItem(expectedRevision,source,target,level,upgrade,null);
    }
    public synchronized Map<String,Object> copyItem(long expectedRevision,ProgressionEditor.ItemRef source,ProgressionEditor.Destination target,int level,int upgrade,Integer quality) {
        checkEditable(expectedRevision);progression.copy(document,source,target,level,upgrade,quality);revision++;return state();
    }
    public synchronized Map<String,Object> allocateMastery(long expectedRevision,int block,String id,int level) {
        checkEditable(expectedRevision);progression.allocateMastery(document,block,id,level);revision++;return state();
    }
    public synchronized Map<String,Object> revert(long expectedRevision,int block,List<String> path) {
        checkEditable(expectedRevision); document.block(block).revert(path); revision++; return state();
    }
    public synchronized Map<String,Object> reset(long expectedRevision) {
        checkEditable(expectedRevision); document.blocks().forEach(SaveBlock::clear); revision++; return state();
    }
    public synchronized byte[] exportHps(long expectedRevision) {
        checkEditable(expectedRevision);
        return codec.write(document);
    }
    private void checkEditable(long expected) {
        if(document==null) throw new IllegalArgumentException("請先載入存檔.");
        if(expected!=revision) throw new IllegalArgumentException("資料版本已變更, 請重新整理後重試.");
        if(!document.checksumValid()) throw new IllegalArgumentException("來源校驗碼不符, 只允許檢視.");
    }
    private List<Map<String,Object>> changeList() {
        List<Map<String,Object>> all=new ArrayList<>();
        for(int i=0;i<document.blocks().size();i++) {
            for(SaveBlock.Change change:document.block(i).changes()) {
                all.add(Map.of("block",i,"path",change.path(),"before",change.before(),"after",change.after()));
            }
        }
        return all;
    }
    private String safeName(String name) {
        if(name==null) name="save.hps";
        name=name.replaceAll("[^\\p{L}\\p{N}._-]","_");
        if(name.length()>120) name=name.substring(name.length()-120);
        return name.toLowerCase(Locale.ROOT).endsWith(".hps")?name:name+".hps";
    }
    private String sha256(byte[] data) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)); }
        catch(NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
