package app.hoh2;

import app.hoh2.format.*;
import app.hoh2.model.*;
import app.hoh2.service.EditorService;
import com.google.gson.Gson;
import java.nio.file.*;
import java.util.*;
import java.io.*;
import java.util.zip.*;

/** Integration checks against supplied saves, with output restricted to a scratch directory. */
public final class Verification {
    private static int checks;
    private static void check(boolean condition,String message) {
        checks++; if(!condition) throw new AssertionError(message);
    }
    private static void rejects(Runnable action,String message) {
        boolean rejected=false;
        try { action.run(); } catch(IllegalArgumentException exception) { rejected=true; }
        check(rejected,message);
    }
    public static void main(String[] args) throws Exception {
        if(args.length!=2) throw new IllegalArgumentException("Verification <sample-folder> <scratch-output>");
        Path root=Path.of(args[0]), output=Path.of(args[1]); Files.createDirectories(output);
        HpsSaveCodec codec=new HpsSaveCodec(new Lz4BlockCodec(),new SValueCodec());
        List<Path> samples;
        try(var paths=Files.walk(root)) { samples=paths.filter(p->p.toString().endsWith(".hps")).toList(); }
        check(!samples.isEmpty(),"No save samples found");
        for(Path path:samples) {
            byte[] original=Files.readAllBytes(path); SaveDocument save=codec.read(original,path.getFileName().toString());
            check(save.checksumValid(),"Source checksum"); check(Arrays.equals(codec.write(save),original),"Identity roundtrip");
            check(save.heroes().size()==(save.version()==2?8:9),"Character count");
            SaveBlock hero=save.heroes().get(1).data();
            hero.set(List.of("name"),"測試角色 - Hero"); hero.set(List.of("level"),"196");
            hero.set(List.of("bonus-stats"),"1234"); save.town().set(List.of("materials","0"),"5000000");
            byte[] edited=codec.write(save); SaveDocument reread=codec.read(edited,"edited.hps");
            check(reread.checksumValid(),"Edited checksum"); check(Arrays.equals(save.header(),reread.header()),"Header preservation");
            check(reread.heroes().get(1).data().value(List.of("name")).equals("測試角色 - Hero"),"UTF-8 rename");
            check(reread.heroes().get(1).data().value(List.of("level")).equals(196),"Int32 edit");
            check(reread.heroes().get(1).data().value(List.of("bonus-stats")).equals(1234),"Compact zero expansion");
            check(reread.town().value(List.of("materials","0")).equals(5000000),"Town resource");
            for(int i=0;i<save.heroes().size();i++) if(i!=1)
                check(Arrays.equals(save.heroes().get(i).data().originalPacked(),reread.heroes().get(i).data().originalPacked()),"Unedited hero preservation");
            for(int i=0;i<save.blocks().size();i++) {
                SaveBlock a=save.block(i),b=reread.block(i);
                Set<List<String>> editedPaths=new HashSet<>(); a.changes().forEach(c->editedPaths.add(c.path()));
                for(SaveBlock.Leaf leaf:a.leaves()) if(!editedPaths.contains(leaf.path())) {
                    ValueNode first=new SValueCodec().decode(a.originalRaw()).at(leaf.path()),second=b.root().at(leaf.path());
                    byte[] rawA=a.originalRaw(),rawB=b.originalRaw();
                    check(Arrays.equals(Arrays.copyOfRange(rawA,first.start(),first.end()),Arrays.copyOfRange(rawB,second.start(),second.end())),"Unedited leaf bytes");
                }
            }
            Files.write(output.resolve("v"+save.version()+"_"+path.getFileName()),edited);
            check(Arrays.equals(Files.readAllBytes(path),original),"Source unchanged");
            rejects(()->hero.set(List.of("level"),"2147483648"),"Int32 overflow rejected");
            rejects(()->hero.set(List.of("level"),"-2147483649"),"Int32 underflow rejected");
            rejects(()->hero.set(List.of("level"),"1.5"),"Fraction rejected");
            rejects(()->hero.set(List.of("name"),"a\0b"),"NUL rejected");
            hero.set(List.of("level"),"2147483647");
            check(codec.read(codec.write(save),"max.hps").heroes().get(1).data().value(List.of("level")).equals(Integer.MAX_VALUE),"Maximum int32 exact");
            byte[] corrupt=original.clone();corrupt[corrupt.length-1]^=1;
            SaveDocument invalid=codec.read(corrupt,"invalid.hps"); check(!invalid.checksumValid(),"Invalid checksum detected");
            rejects(()->codec.write(invalid),"Invalid checksum export blocked");
            EditorService service=new EditorService(codec); Map<String,Object> state=service.open(original,path.getFileName().toString());
            long revision=((Number)state.get("revision")).longValue();
            rejects(()->service.apply(revision,List.of(new EditorService.Edit(2,List.of("level"),"200"),new EditorService.Edit(2,List.of("level"),"2147483648"))),"Batch atomicity rejects invalid second field");
            check(((Number)service.state().get("changes")).intValue()==0,"No partial edits");
            rejects(()->service.apply(revision-1,List.of()),"Stale revision rejected");
            state=service.apply(revision,List.of(new EditorService.Edit(2,List.of("level"),"200")));
            byte[] direct=service.exportHps(((Number)state.get("revision")).longValue());
            SaveDocument exported=codec.read(direct,"0.hps");
            check(exported.checksumValid(),"Direct HPS checksum");
            check(exported.heroes().get(1).data().value(List.of("level")).equals(200),"Direct HPS edit");
            for(int length:new int[]{0,4,10,30,100,original.length-5})
                rejects(()->codec.read(Arrays.copyOf(original,length),"truncated.hps"),"Truncated input rejected");
            System.out.println("PASS v"+save.version()+" "+path.getFileName()+" / "+save.heroes().size()+" records");
        }
        Lz4BlockCodec lz4=new Lz4BlockCodec(); Random random=new Random(42);
        for(int length:new int[]{1,14,15,16,255,270,10000}) {
            byte[] data=new byte[length];random.nextBytes(data);
            check(Arrays.equals(data,lz4.decompress(lz4.compress(data),data.length)),"LZ4 literal boundaries");
        }
        rejects(()->lz4.decompress(new byte[]{0,0,0},5),"Zero LZ4 offset rejected");
        rejects(()->new SValueCodec().decode(new byte[]{(byte)255}),"Unknown tag rejected");
        System.out.println("PASS: "+checks+" checks across "+samples.size()+" samples");
    }
}
