package app.hoh2.service;

import app.hoh2.model.*;
import java.io.ByteArrayOutputStream;
import java.nio.*;
import java.util.*;

/** Game-script-backed views. Item identifiers and modifier combinations are copied, never guessed. */
public final class ProgressionEditor {
    private static final List<String> MATERIALS=List.of("gold","wood","stone","iron","crystals","dust","ore");
    public record ItemRef(int block,List<String> path) {}
    public record Destination(int block,List<String> path,String name) {}
    public List<Destination> destinations(SaveDocument document) {
        List<Destination> result=new ArrayList<>();
        ValueNode stash=document.town().root().members().get("town-stash");
        if(stash!=null&&stash.kind()==ValueKind.ARRAY) for(int i=0;i<stash.elements().size();i++) {
            ValueNode tab=stash.elements().get(i);
            if(tab.kind()!=ValueKind.OBJECT)continue;
            ValueNode items=tab.members().get("items"),name=tab.members().get("name");
            if(items!=null&&items.kind()==ValueKind.ARRAY) result.add(new Destination(0,List.of("town-stash",""+i,"items"),name==null?""+i:String.valueOf(name.value())));
        }
        for(int i=0;i<document.heroes().size();i++) {
            Hero hero=document.heroes().get(i);ValueNode inventory=hero.data().root().members().get("equipment");
            if(hero.id()!=0&&inventory!=null&&inventory.kind()==ValueKind.ARRAY)
                result.add(new Destination(i+1,List.of("equipment"),hero.data().root().members().containsKey("name")?String.valueOf(hero.data().root().child("name").value()):"ID "+Long.toUnsignedString(hero.id())));
        }
        return result;
    }
    public List<Map<String,Object>> items(SaveDocument document,int block) {
        List<Map<String,Object>> result=new ArrayList<>();
        for(Destination destination:destinations(document)) if(destination.block()==block)
            collect(document.block(block),destination.path(),destination.name(),result);
        if(block>0&&document.heroes().get(block-1).id()!=0) {
            ValueNode equipped=document.block(block).root().members().get("equipped");
            if(equipped!=null&&equipped.kind()==ValueKind.ARRAY)collect(document.block(block),List.of("equipped"),"equipped",result);
        }
        return result;
    }
    private void collect(SaveBlock block,List<String> path,String container,List<Map<String,Object>> result) {
        ValueNode array=block.root().at(path);
        for(int i=0;i<array.elements().size();i++) {
            ValueNode item=array.elements().get(i);if(!equipment(item))continue;
            List<String> itemPath=new ArrayList<>(path);itemPath.add(""+i);
            result.add(Map.of("path",List.copyOf(itemPath),"container",container,"id",String.valueOf(item.elements().get(1).value()),
                "quality",item.elements().get(0).value(),"level",item.elements().get(3).value(),"upgrade",item.elements().get(4).value(),"modifierCount",item.elements().size()-7));
        }
    }
    public boolean equipment(ValueNode item) {
        if(item.kind()!=ValueKind.ARRAY||item.elements().size()<7)return false;
        List<ValueNode> a=item.elements();
        if(a.get(2).kind()!=ValueKind.FLOAT32)return false;
        for(int i=0;i<a.size();i++)if(i!=2&&a.get(i).kind()!=ValueKind.INT32)return false;
        return Set.of(1,2,4,8).contains(a.get(0).value());
    }
    public void copy(SaveDocument document,ItemRef source,Destination target,int level,int upgrade) {
        copy(document,source,target,level,upgrade,null);
    }
    public void copy(SaveDocument document,ItemRef source,Destination target,int level,int upgrade,Integer quality) {
        if(quality!=null)validateQuality(quality);
        if(source==null||target==null||source.path()==null||target.path()==null||source.path().size()>8)
            throw new IllegalArgumentException("裝備來源或目的地不完整.");
        if(!destinations(document).stream().anyMatch(d->d.block()==target.block()&&d.path().equals(target.path())))
            throw new IllegalArgumentException("無效的背包或倉庫目的地.");
        if(!items(document,source.block()).stream().anyMatch(i->i.get("path").equals(source.path())))
            throw new IllegalArgumentException("來源不是可複製的裝備.");
        validateLevel(level,upgrade);
        SaveBlock from=document.block(source.block()),to=document.block(target.block());
        ValueNode node=from.root().at(source.path()),array=to.root().at(target.path());
        if(array.elements().size()>=1000)throw new IllegalArgumentException("此容器已達編輯器的 1000 件上限.");
        byte[] data=from.bytes(source.path());ValueNode standalone=new app.hoh2.format.SValueCodec().decodeValue(data);
        ByteArrayOutputStream item=new ByteArrayOutputStream();
        for(int i=0;i<standalone.elements().size();i++) {
            ValueNode child=standalone.elements().get(i);
            item.writeBytes(i==0&&quality!=null?child.encode(quality):i==3?child.encode(level):i==4?child.encode(upgrade):Arrays.copyOfRange(data,child.start(),child.end()));
        }
        byte[] copy=arrayBytes(standalone.elements().size(),item.toByteArray());
        ByteArrayOutputStream contents=new ByteArrayOutputStream();
        byte[] raw=to.editedRaw();for(ValueNode child:array.elements())contents.write(raw,child.start(),child.end()-child.start());
        contents.writeBytes(copy);to.replaceContainer(target.path(),arrayBytes(array.elements().size()+1,contents.toByteArray()));
    }
    public static void validateLevel(int level,int upgrade) {
        if(level<1)throw new IllegalArgumentException("裝備等級必須介於 1 到 2147483647.");
        if(upgrade<0)throw new IllegalArgumentException("裝備強化等級必須介於 0 到 2147483647.");
    }
    public static void validateQuality(int quality) {
        if(!Set.of(1,2,4,8).contains(quality))throw new IllegalArgumentException("品質只支援普通, 優良, 稀有或史詩.");
    }
    private static byte[] arrayBytes(int count,byte[] contents) {
        ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(1);
        out.writeBytes(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(count).array());out.writeBytes(contents);return out.toByteArray();
    }
    public List<Map<String,Object>> masteries(SaveBlock block) {
        ValueNode array=block.root().members().get("weapon-masteries");List<Map<String,Object>> result=new ArrayList<>();
        if(array==null||array.kind()!=ValueKind.ARRAY||array.elements().size()%3!=0)return result;
        for(int i=0;i<array.elements().size();i+=3) {
            List<ValueNode> a=array.elements();
            if(a.get(i).kind()!=ValueKind.INT32||a.get(i+1).kind()!=ValueKind.INT32||a.get(i+2).kind()!=ValueKind.INT32) return List.of();
            result.add(Map.of("id",String.valueOf(a.get(i).value()),"path",List.of("weapon-masteries",""+(i+1)),"level",a.get(i+1).value(),"name",MasteryCatalog.name(String.valueOf(a.get(i).value()))));
        }
        return result;
    }
    public List<Map<String,Object>> donations(SaveBlock block) {
        List<Map<String,Object>> result=new ArrayList<>();ValueNode stats=block.root().members().get("stats-town");
        if(stats==null||stats.kind()!=ValueKind.OBJECT)return result;
        ValueNode array=stats.members().get("stats");if(array==null||array.kind()!=ValueKind.ARRAY||array.elements().size()%5!=0)return result;
        List<ValueNode> a=array.elements();
        for(int i=0;i<a.size();i+=5) {
            if(a.get(i).kind()!=ValueKind.STRING)continue;
            String id=String.valueOf(a.get(i).value());
            if(id.startsWith("chapel-revive-")&&MATERIALS.contains(id.substring(14))&&a.get(i+2).kind()==ValueKind.INT64)
                result.add(Map.of("material",id.substring(14),"path",List.of("stats-town","stats",""+(i+2)),"value",String.valueOf(a.get(i+2).value())));
        }
        return result;
    }
    public void allocateMastery(SaveDocument document,int block,String id,int level) {
        if(block<1||document.heroes().get(block-1).id()==0)throw new IllegalArgumentException("請選擇完整角色.");
        if(level<0)throw new IllegalArgumentException("專精等級必須介於 0 到 2147483647.");
        boolean known=MasteryCatalog.known(id)||document.heroes().stream().filter(h->h.id()!=0).anyMatch(h->masteries(h.data()).stream().anyMatch(m->m.get("id").equals(id)));
        if(!known)throw new IllegalArgumentException("此存檔沒有可驗證的專精識別碼.");
        SaveBlock target=document.block(block);
        for(Map<String,Object> mastery:masteries(target))if(mastery.get("id").equals(id)) {
            @SuppressWarnings("unchecked") List<String> path=(List<String>)mastery.get("path");target.set(path,""+level);return;
        }
        ValueNode array=target.root().child("weapon-masteries");
        if(array.kind()!=ValueKind.ARRAY||array.elements().size()%3!=0||array.elements().size()>3000||array.elements().stream().anyMatch(n->n.kind()!=ValueKind.INT32))throw new IllegalArgumentException("專精資料結構不符.");
        if(level==0)return;
        ByteArrayOutputStream contents=new ByteArrayOutputStream();byte[] raw=target.editedRaw();
        for(ValueNode child:array.elements())contents.write(raw,child.start(),child.end()-child.start());
        ValueNode integer=new ValueNode(5,0,0,ValueKind.INT32,0);
        contents.writeBytes(integer.encode(Integer.valueOf(id)));contents.writeBytes(integer.encode(level));contents.writeBytes(integer.encode(0));
        target.replaceContainer(List.of("weapon-masteries"),arrayBytes(array.elements().size()+3,contents.toByteArray()));
    }
    /** Restrict recognized feature fields even when submitted through the generic field editor. */
    public void validate(SaveDocument document,EditorService.Edit edit) {
        List<String> path=edit.path();SaveBlock block=document.block(edit.block());
        for(Map<String,Object> item:items(document,edit.block())) {
            @SuppressWarnings("unchecked") List<String> parent=(List<String>)item.get("path");
            if(path.size()!=parent.size()+1||!path.subList(0,parent.size()).equals(parent))continue;
            String field=path.get(path.size()-1);
            if(!Set.of("0","3","4").contains(field))throw new IllegalArgumentException("裝備識別與詞綴欄位不開放直接改寫, 請複製有效裝備.");
            int value=(Integer)block.root().at(path).parseInput(edit.value());
            if(field.equals("0")){validateQuality(value);continue;}
            validateLevel(field.equals("3")?value:((Number)item.get("level")).intValue(),field.equals("4")?value:((Number)item.get("upgrade")).intValue());
        }
        for(Map<String,Object> mastery:masteries(block)) {
            @SuppressWarnings("unchecked") List<String> level=(List<String>)mastery.get("path");
            if(path.size()==2&&path.get(0).equals("weapon-masteries")&&Integer.parseInt(path.get(1))/3==Integer.parseInt(level.get(1))/3) {
                if(!path.equals(level))throw new IllegalArgumentException("專精識別與保留欄位不開放直接改寫.");
                int value=(Integer)block.root().at(path).parseInput(edit.value());
                if(value<0)throw new IllegalArgumentException("專精等級必須介於 0 到 2147483647.");
            }
        }
        if(edit.block()==0)for(Map<String,Object> donation:donations(block))if(path.equals(donation.get("path"))) {
            long value=(Long)block.root().at(path).parseInput(edit.value());
            if(value<0||(!donation.get("material").equals("gold")&&value>Integer.MAX_VALUE))throw new IllegalArgumentException("捐贈餘額超出遊戲材料範圍.");
        }
    }
}
