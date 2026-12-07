package app.hoh2;

import app.hoh2.format.*;
import app.hoh2.service.*;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.util.*;

public final class CatalogVerification {
    private static int checks;
    private static void check(boolean ok,String text){checks++;if(!ok)throw new AssertionError(text);}
    @SuppressWarnings("unchecked")
    public static void main(String[] args)throws Exception {
        Path scratch=Path.of(args[0]);Files.createDirectories(scratch);
        byte[] bytes=Files.readAllBytes(Path.of(args[1]));
        HpsSaveCodec codec=new HpsSaveCodec(new Lz4BlockCodec(),new SValueCodec());
        Path local=scratch.resolve("local"),cloud=scratch.resolve("cloud");Files.createDirectories(local);Files.createDirectories(cloud);
        for(String name:List.of("0.hps","0_2.hps","0_9.hps","0.hps.bak","other.hps","4294967296.hps"))Files.write(local.resolve(name),bytes);
        Files.write(cloud.resolve("0_1.hps"),bytes);
        Files.setLastModifiedTime(local.resolve("0.hps"),FileTime.fromMillis(1000));
        Files.setLastModifiedTime(local.resolve("0_2.hps"),FileTime.fromMillis(3000));
        Files.setLastModifiedTime(local.resolve("0_9.hps"),FileTime.fromMillis(2000));
        SaveCatalog catalog=new SaveCatalog(List.of(new SaveCatalog.Source(local,"本機","local"),new SaveCatalog.Source(cloud,"雲端","steam")));
        var entries=(List<Map<String,Object>>)catalog.scan().get("entries");
        check(entries.size()==2,"Sources kept separate, non-profile names excluded");
        check(entries.get(0).get("fileName").equals("0_2.hps"),"Select timestamp rather than backup number");
        check(entries.get(0).get("candidates").equals(3),"Ignore .bak");
        String id=(String)entries.get(0).get("id");
        Files.setLastModifiedTime(local.resolve("0_9.hps"),FileTime.fromMillis(4000));
        check(catalog.openLatest(id).fileName().equals("0_9.hps"),"Refresh latest immediately before open");
        Files.setLastModifiedTime(local.resolve("0_2.hps"),FileTime.fromMillis(4000));
        entries=(List<Map<String,Object>>)catalog.scan().get("entries");
        check(Boolean.TRUE.equals(entries.get(0).get("tied")),"Timestamp tie exposed");
        check(catalog.openLatest(id).fileName().equals("0_2.hps"),"Stable tie-break");
        boolean rejected=false;try{catalog.openLatest("../../secret");}catch(IllegalArgumentException e){rejected=true;}
        check(rejected,"Only catalog IDs accepted");
        check(SaveCatalog.exportName("1000_9.hps").equals("1000.hps"),"Backup filename normalized");
        check(SaveCatalog.exportName("0003_1.HPS").equals("3.hps"),"Leading zero normalization");
        check(SaveCatalog.exportName("arbitrary.hps").equals("0.hps"),"Manual file numeric default");
        EditorService service=new EditorService(codec);var state=service.open(catalog.openLatest(id));
        check(((Map<?,?>)state.get("source")).get("kind").equals("local"),"Source metadata exposed");
        byte[] result=service.exportHps(((Number)state.get("revision")).longValue());
        check(Arrays.equals(result,bytes),"Direct HPS identity");
        check(codec.read(result,"0.hps").checksumValid(),"Direct export valid");
        check(Arrays.equals(Files.readAllBytes(local.resolve("0_2.hps")),bytes),"No file writes during catalog or export");
        System.out.println("PASS: "+checks+" catalog and direct export checks");
    }
}
