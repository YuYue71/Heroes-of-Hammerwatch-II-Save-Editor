package app.hoh2;

import app.hoh2.service.LanguagePreferences;
import java.nio.file.*;

public final class LanguageVerification {
    private static int checks;
    private static void check(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception {
        Path scratch=Path.of(args[0]);Files.createDirectories(scratch);
        Path directory=scratch.resolve("preferences");
        LanguagePreferences preferences=new LanguagePreferences(directory);
        check(preferences.language().equals("zh"),"Default Chinese");
        check(Boolean.TRUE.equals(preferences.save("en").get("persisted")),"Persist English");
        check(new LanguagePreferences(directory).language().equals("en"),"Restore after a new application instance");
        boolean rejected=false;try{preferences.save("de");}catch(IllegalArgumentException e){rejected=true;}
        check(rejected&&preferences.language().equals("en"),"Invalid language cannot change preference");
        preferences.save("zh");check(new LanguagePreferences(directory).language().equals("zh"),"Persist Chinese");
        Files.writeString(directory.resolve("preferences.properties"),"language=invalid");
        check(new LanguagePreferences(directory).language().equals("zh"),"Invalid stored value falls back");
        Files.writeString(directory.resolve("preferences.properties"),"language=\\uZZZZ");
        check(new LanguagePreferences(directory).language().equals("zh"),"Malformed preferences do not prevent startup");
        Path blocked=scratch.resolve("not-a-directory");Files.writeString(blocked,"test");
        LanguagePreferences memoryOnly=new LanguagePreferences(blocked);
        check(Boolean.FALSE.equals(memoryOnly.save("en").get("persisted")),"Persistence failure is reported");
        check(memoryOnly.language().equals("en"),"Language still applies in the current session");
        System.out.println("PASS: "+checks+" language preference checks");
    }
}
