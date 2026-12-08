package app.hoh2;

import app.hoh2.format.*;
import app.hoh2.model.*;
import app.hoh2.service.*;
import java.nio.file.*;
import java.util.*;

public final class PlayedSaveVerification {
    private static int checks;
    private static void check(boolean ok,String message) {checks++;if(!ok)throw new AssertionError(message);}
    public static void main(String[] args) throws Exception {
        Path game=Path.of(args[0]),scratch=Path.of(args[1]);Files.createDirectories(scratch);
        HpsSaveCodec codec=new HpsSaveCodec(new Lz4BlockCodec(),new SValueCodec());
        LocalGameRules rules=LocalGameRules.load(game);check(rules.loaded(),"Installed accomplishment rules load");
        int files=0,runs=0,invalid=0;
        try(var paths=Files.list(game.resolve("saves"))) {
            for(Path path:paths.filter(p->p.toString().endsWith(".hps")).toList()) {
                byte[] original=Files.readAllBytes(path);SaveDocument doc=codec.read(original,path.getFileName().toString());
                if(!doc.checksumValid()) {
                    boolean rejected=false;try{codec.write(doc);}catch(IllegalArgumentException e){rejected=true;}
                    check(rejected,"Invalid checksum export blocked");invalid++;continue;
                }
                check(Arrays.equals(codec.write(doc),original),"Identity "+path.getFileName());
                for(Hero h:doc.heroes())if(h.id()!=0) {
                    Map<String,Object> summary=new AttributePointSummary(rules).summarize(h.data(),doc.town());
                    if(!h.data().root().members().containsKey("class")){check(Boolean.FALSE.equals(summary.get("available")),"Uninitialized record has no point summary");continue;}
                    check(Boolean.TRUE.equals(summary.get("available")),"Attribute summary available");
                    check(Boolean.TRUE.equals(summary.get("includesAccomplishmentRewards")),"Accomplishment reward included");
                    if(h.run().present()) {
                        runs++;check(h.run().storedBytes()>4,"Run bytes stored");
                        check(!h.run().sceneName().isBlank(),"Scene name");
                        h.data().set(List.of("name"),"Run preservation test");
                        h.data().set(List.of("bonus-stats"),"1234");
                    }
                }
                byte[] edited=codec.write(doc);SaveDocument reread=codec.read(edited,"edited.hps");
                for(int i=0;i<doc.heroes().size();i++)
                    check(Arrays.equals(doc.heroes().get(i).run().original(),reread.heroes().get(i).run().original()),"Run bytes preserved after editing");
                Files.write(scratch.resolve(path.getFileName()),edited);
                check(Arrays.equals(Files.readAllBytes(path),original),"Source unchanged");files++;
                if(path.getFileName().toString().equals("0_2.hps")) {
                    var hero=doc.heroes().stream().filter(h->h.id()!=0).findFirst().orElseThrow();
                    Map<String,Object> summary=new AttributePointSummary(rules).summarize(hero.data(),doc.town());
                    System.out.println("Normal priest allocation summary: "+summary);
                }
            }
        }
        check(runs>0,"At least one real saved run tested");
        System.out.println("PASS: "+checks+" checks across "+files+" played saves, "+runs+" saved adventure segments; "+invalid+" invalid-checksum saves kept read-only");
    }
}

