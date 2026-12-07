package app.hoh2.service;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** A user preference belongs outside the portable app, whose HTTP port changes each launch. */
public final class LanguagePreferences {
    private final Path file;
    private String language="zh";
    public LanguagePreferences(Path directory) {
        file=directory.resolve("preferences.properties");
        try(InputStream input=Files.newInputStream(file)) {
            Properties properties=new Properties();properties.load(input);
            language="en".equals(properties.getProperty("language"))?"en":"zh";
        }catch(IOException|SecurityException|IllegalArgumentException ignored) {}
    }
    public synchronized String language() {return language;}
    public synchronized Map<String,Object> save(String value) {
        if(!"zh".equals(value)&&!"en".equals(value))throw new IllegalArgumentException("Invalid interface language.");
        language=value;Path temporary=null;
        try {
            Files.createDirectories(file.getParent());temporary=Files.createTempFile(file.getParent(),"language-",".tmp");
            Properties properties=new Properties();properties.setProperty("language",value);
            try(OutputStream output=Files.newOutputStream(temporary)) {properties.store(output,"HoH2 Save Editor preferences");}
            try {Files.move(temporary,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException e) {Files.move(temporary,file,StandardCopyOption.REPLACE_EXISTING);}
            return Map.of("language",language,"persisted",true);
        }catch(IOException|SecurityException e) {return Map.of("language",language,"persisted",false);}
        finally {if(temporary!=null)try{Files.deleteIfExists(temporary);}catch(IOException|SecurityException ignored){}}
    }
    public static LanguagePreferences discover(String[] args) {
        for(int i=0;i+1<args.length;i++)if(args[i].equals("--preferences-dir"))return new LanguagePreferences(Path.of(args[i+1]).toAbsolutePath());
        String local=System.getenv("LOCALAPPDATA");
        return new LanguagePreferences(local==null?Path.of(System.getProperty("user.home"),".hoh2-save-editor"):Path.of(local,"HoH2SaveEditor"));
    }
}
