package app.hoh2;

import app.hoh2.format.*;
import app.hoh2.model.*;
import app.hoh2.service.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class TypeLimitVerification {
    private static int checks;
    private static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    private static void rejects(Runnable action){boolean rejected=false;try{action.run();}catch(IllegalArgumentException e){rejected=true;}check(rejected,"Invalid value rejected atomically");}
    @SuppressWarnings("unchecked")
    public static void main(String[] args)throws Exception {
        byte[] original=Files.readAllBytes(Path.of(args[0]));
        HpsSaveCodec codec=new HpsSaveCodec(new Lz4BlockCodec(),new SValueCodec());
        ProgressionEditor editor=new ProgressionEditor();SaveDocument d=codec.read(original,"3.hps");
        Set<String> ids=new HashSet<>();for(var hero:d.heroes())for(var m:editor.masteries(hero.data()))ids.add((String)m.get("id"));
        for(var entry:MasteryCatalog.entries()) {
            check(ids.contains(entry.get("id")),"All eleven IDs present in supplied fully allocated save");
            check(Integer.toString(hash(entry.get("key"))).equals(entry.get("id")),"Names independently match game hash");
        }
        int target=0;for(int i=1;i<d.blocks().size();i++)if(d.heroes().get(i-1).id()!=0&&d.block(i).root().members().containsKey("class")){target=i;break;}
        check(target>0,"Complete hero found");final int heroBlock=target;
        EditorService service=new EditorService(codec);var state=service.open(original,"3.hps");long rev=((Number)state.get("revision")).longValue();
        for(var entry:MasteryCatalog.entries()) {state=service.allocateMastery(rev++,heroBlock,entry.get("id"),Integer.MAX_VALUE);}
        SaveDocument result=codec.read(service.exportHps(rev),"3.hps");
        for(var m:editor.masteries(result.block(target)))check(((Number)m.get("level")).intValue()==Integer.MAX_VALUE,"Mastery max exact");
        var sourceSection=((List<Map<String,Object>>)state.get("sections")).stream().filter(s->!((List<?>)s.get("items")).isEmpty()).findFirst().orElseThrow();
        var sourceItem=((List<Map<String,Object>>)sourceSection.get("items")).get(0);
        var source=new ProgressionEditor.ItemRef(((Number)sourceSection.get("index")).intValue(),(List<String>)sourceItem.get("path"));
        var destination=editor.destinations(d).get(0);
        for(int quality:List.of(1,2,4,8)) {
            state=service.copyItem(rev++,source,destination,Integer.MAX_VALUE,Integer.MAX_VALUE,quality);
            var section=((List<Map<String,Object>>)state.get("sections")).stream().filter(s->((Number)s.get("index")).intValue()==destination.block()).findFirst().orElseThrow();
            var items=(List<Map<String,Object>>)section.get("items");var appended=items.get(items.size()-1);List<String> parent=(List<String>)appended.get("path");
            result=codec.read(service.exportHps(rev),"3.hps");
            check(result.block(destination.block()).value(append(parent,"0")).equals(quality),"Copy quality exact");
            check(result.block(destination.block()).value(append(parent,"3")).equals(Integer.MAX_VALUE),"Copy item level max exact");
            check(result.block(destination.block()).value(append(parent,"4")).equals(Integer.MAX_VALUE),"Copy upgrade max exact");
            for(int next:List.of(8,4,2,1)) {
                service.apply(rev++,List.of(new EditorService.Edit(destination.block(),append(parent,"0"),""+next)));
                check(codec.read(service.exportHps(rev),"3.hps").block(destination.block()).value(append(parent,"0")).equals(next),"Quality change roundtrip");
            }
            byte[] before=service.exportHps(rev);long expected=rev;
            rejects(()->service.apply(expected,List.of(new EditorService.Edit(destination.block(),append(parent,"3"),"2147483648"))));
            rejects(()->service.apply(expected,List.of(new EditorService.Edit(destination.block(),append(parent,"4"),"2147483648"))));
            rejects(()->service.apply(expected,List.of(new EditorService.Edit(destination.block(),append(parent,"0"),"16"))));
            check(Arrays.equals(before,service.exportHps(rev)),"Rejected batch preserves state");
        }
        var masteryPath=(List<String>)editor.masteries(result.block(target)).get(0).get("path");long expected=rev;
        rejects(()->service.apply(expected,List.of(new EditorService.Edit(heroBlock,masteryPath,"2147483648"))));
        rejects(()->service.allocateMastery(expected,heroBlock,MasteryCatalog.entries().get(0).get("id"),-1));
        service.reset(rev++);check(Arrays.equals(original,service.exportHps(rev)),"Full reset restores source");
        check(Arrays.equals(original,Files.readAllBytes(Path.of(args[0]))),"Source untouched");
        System.out.println("PASS: "+checks+" type-limit, quality and mastery identification checks");
    }
    private static List<String> append(List<String> path,String part){var p=new ArrayList<>(path);p.add(part);return p;}
    private static int mix(int k){return Integer.rotateLeft(k*0xcc9e2d51,15)*0x1b873593;}
    private static int hash(String value){
        byte[] b=value.getBytes(StandardCharsets.UTF_8);int h=0xf808409c,i=0;
        while(i+4<=b.length){int k=0;for(int j=0;j<4;j++)k|=(b[i+j]&255)<<(8*j);h=Integer.rotateLeft(h^mix(k),13)*5+0xe6546b64;i+=4;}
        int tail=0;for(int j=0;i+j<b.length;j++)tail|=(b[i+j]&255)<<(8*j);h^=mix(tail);h^=b.length;
        h^=h>>>16;h*=0x85ebca6b;h^=h>>>13;h*=0xc2b2ae35;return h^(h>>>16);
    }
}
