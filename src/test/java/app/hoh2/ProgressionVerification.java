package app.hoh2;

import app.hoh2.format.*;
import app.hoh2.model.*;
import app.hoh2.service.*;
import java.nio.file.*;
import java.util.*;

/** Reads caller-supplied private saves; writes only to the caller's scratch directory. */
public final class ProgressionVerification {
    private static int checks;
    private static void check(boolean condition,String message){checks++;if(!condition)throw new AssertionError(message);}
    private static void rejects(Runnable action){boolean rejected=false;try{action.run();}catch(IllegalArgumentException|IndexOutOfBoundsException e){rejected=true;}check(rejected,"Invalid operation rejected");}
    @SuppressWarnings("unchecked")
    public static void main(String[] args)throws Exception {
        if(args.length<2)throw new IllegalArgumentException("ProgressionVerification <scratch> <sample>...");
        Path scratch=Path.of(args[0]);Files.createDirectories(scratch);
        HpsSaveCodec codec=new HpsSaveCodec(new Lz4BlockCodec(),new SValueCodec());ProgressionEditor editor=new ProgressionEditor();
        boolean sawMastery=false,sawItem=false,sawDonation=false;
        for(int sample=1;sample<args.length;sample++) {
            Path file=Path.of(args[sample]);byte[] original=Files.readAllBytes(file);SaveDocument d=codec.read(original,file.getFileName().toString());
            check(d.checksumValid(),"Valid sample");check(Arrays.equals(original,codec.write(d)),"Identity roundtrip");
            EditorService service=new EditorService(codec);var state=service.open(original,"999.hps");long revision=((Number)state.get("revision")).longValue();
            var donations=editor.donations(d.town());
            for(var donation:donations) {
                List<String> path=(List<String>)donation.get("path");
                service.apply(revision,List.of(new EditorService.Edit(0,path,"123456")));revision++;
                rejects(()->service.apply(((Number)service.state().get("revision")).longValue(),List.of(new EditorService.Edit(0,path,"-1"))));
                SaveDocument reread=codec.read(service.exportHps(revision),"999.hps");
                check(reread.town().value(path).equals(123456L),"Donation balance exact");sawDonation=true;
            }
            ProgressionEditor.ItemRef source=null;
            for(int block=0;block<d.blocks().size()&&source==null;block++)for(var item:editor.items(d,block)) {source=new ProgressionEditor.ItemRef(block,(List<String>)item.get("path"));break;}
            if(source!=null&&!editor.destinations(d).isEmpty()) {
                sawItem=true;var sourceRef=source;byte[] sourceData=d.block(source.block()).bytes(source.path());
                for(var target:editor.destinations(d)) {
                    SaveBlock b=d.block(target.block());int count=b.root().at(target.path()).elements().size();
                    editor.copy(d,source,target,30,50);editor.copy(d,source,target,20,0);
                    check(b.root().at(target.path()).elements().size()==count+2,"Two appended items");
                    List<String> path=new ArrayList<>(target.path());path.add(""+count);List<String> upgrade=new ArrayList<>(path);upgrade.add("4");b.set(upgrade,"25");
                    byte[] exported=codec.write(d);SaveDocument reread=codec.read(exported,"999.hps");
                    check(reread.checksumValid(),"Structural export checksum");check(reread.block(target.block()).value(upgrade).equals(25),"Edit appended item");
                    check(Arrays.equals(sourceData,d.block(source.block()).bytes(source.path())),"Source item retained");
                    byte[] newItem=b.bytes(path);ValueNode node=new SValueCodec().decodeValue(newItem),old=new SValueCodec().decodeValue(sourceData);
                    for(int i=0;i<old.elements().size();i++)if(i!=3&&i!=4) {
                        ValueNode a=old.elements().get(i),c=node.elements().get(i);
                        check(Arrays.equals(Arrays.copyOfRange(sourceData,a.start(),a.end()),Arrays.copyOfRange(newItem,c.start(),c.end())),"Identifier and modifiers preserved");
                    }
                    for(int block=0;block<d.blocks().size();block++)if(block!=target.block())check(Arrays.equals(d.block(block).originalPacked(),reread.block(block).originalPacked()),"Unrelated block preserved");
                    for(int h=0;h<d.heroes().size();h++)check(Arrays.equals(d.heroes().get(h).run().original(),reread.heroes().get(h).run().original()),"Adventure bytes retained");
                    rejects(()->editor.copy(d,sourceRef,target,1,-1));rejects(()->editor.copy(d,sourceRef,target,0,0));
                    b.revert(target.path());check(Arrays.equals(original,codec.write(d)),"Container revert restores original bytes");
                }
                var target=editor.destinations(d).get(0);
                service.copyItem(revision,source,target,15,10);revision++;
                rejects(()->service.copyItem(0,sourceRef,target,1,0));
                byte[] bytes=service.exportHps(revision);Files.write(scratch.resolve("sample-"+sample+".hps"),bytes);
                check(codec.read(bytes,"999.hps").checksumValid(),"Service structural export");
                service.reset(revision++);check(Arrays.equals(original,service.exportHps(revision)),"Reset discards donation and item edits");
            }
            for(int block=1;block<d.blocks().size();block++)for(var mastery:editor.masteries(d.block(block))) {
                sawMastery=true;String id=(String)mastery.get("id");
                for(int target=1;target<d.blocks().size();target++)if(d.heroes().get(target-1).id()!=0&&d.block(target).root().members().containsKey("weapon-masteries")) {
                    editor.allocateMastery(d,target,id,7);var found=editor.masteries(d.block(target)).stream().filter(m->m.get("id").equals(id)).findFirst().orElseThrow();
                    SaveDocument reread=codec.read(codec.write(d),"999.hps");check(reread.block(target).value((List<String>)found.get("path")).equals(7),"Mastery allocation roundtrip");
                    d.block(target).clear();
                }
                int targetBlock=block;rejects(()->editor.allocateMastery(d,targetBlock,"123",1));
            }
            check(Arrays.equals(original,Files.readAllBytes(file)),"Private source unchanged");
        }
        check(sawItem&&sawDonation&&sawMastery,"All requested features exercised");
        System.out.println("PASS: "+checks+" progression checks");
    }
}

