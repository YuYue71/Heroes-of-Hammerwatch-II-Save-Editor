package app.hoh2;

import app.hoh2.format.*;
import app.hoh2.model.*;
import app.hoh2.service.EditorService;
import java.nio.file.*;
import java.util.*;

public final class InitialSaveVerification {
    public static void main(String[] args) throws Exception {
        byte[] input=Files.readAllBytes(Path.of(args[0]));
        HpsSaveCodec codec=new HpsSaveCodec(new Lz4BlockCodec(),new SValueCodec());
        SaveDocument save=codec.read(input,"1.hps");
        require(save.version()==3,"v3"); require(save.checksumValid(),"checksum");
        require(!save.town().present(),"absent town");
        require(save.town().root().members().isEmpty(),"no invented town fields");
        require(save.heroes().size()==1 && save.heroes().get(0).id()==0,"one initial ID-0 record");
        SaveBlock initial=save.heroes().get(0).data();
        require(initial.value(List.of("name")).equals(""),"empty name");
        require(!initial.root().members().containsKey("class"),"no class stored");
        require(initial.value(List.of("level")).equals(0),"level zero");
        require(initial.value(List.of("experience")).equals(0),"experience zero");
        for(ValueNode n:initial.root().child("materials").elements()) require(n.value().equals(0),"initial material zero");
        require(Arrays.equals(codec.write(save),input),"byte-identical roundtrip");
        EditorService service=new EditorService(codec); Map<String,Object> state=service.open(input,"1.hps");
        require(((Number)state.get("heroCount")).longValue()==0,"zero independently saved heroes");
        require(((Number)state.get("initialRecordCount")).longValue()==1,"initial record visible in metadata");
        long revision=((Number)state.get("revision")).longValue();
        boolean rejected=false;
        try {service.apply(revision,List.of(new EditorService.Edit(1,List.of("level"),"10")));}
        catch(IllegalArgumentException e) {rejected=true;}
        require(rejected,"initial record cannot be edited through service");
        require(Arrays.equals(Files.readAllBytes(Path.of(args[0])),input),"source unchanged");
        System.out.println("PASS: initial v3 save, empty town, ID-0 record, source identity, service read-only behavior");
    }
    private static void require(boolean ok,String text) {if(!ok)throw new AssertionError(text);}
}
