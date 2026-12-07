package app.hoh2;

import app.hoh2.format.*;
import app.hoh2.service.EditorService;
import app.hoh2.service.LocalGameRules;
import app.hoh2.service.SaveCatalog;
import app.hoh2.service.LanguagePreferences;
import app.hoh2.web.EditorServer;
import java.awt.Desktop;
import java.util.Arrays;

public final class Main {
    public static void main(String[] args) throws Exception {
        HpsSaveCodec codec=new HpsSaveCodec(new Lz4BlockCodec(),new SValueCodec());
        LocalGameRules rules=LocalGameRules.discover(args,java.nio.file.Path.of(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI()));
        SaveCatalog catalog=SaveCatalog.discover(args,java.nio.file.Path.of(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI()));
        EditorServer server=new EditorServer(new EditorService(codec,rules),catalog,LanguagePreferences.discover(args));
        Runtime.getRuntime().addShutdownHook(new Thread(server::close));
        server.start(); System.out.println(server.uri()); System.out.flush();
        if(!Arrays.asList(args).contains("--no-browser") && Desktop.isDesktopSupported()) {
            try { Desktop.getDesktop().browse(server.uri()); }
            catch(Exception e) { System.err.println("請在瀏覽器開啟上方本機網址."); }
        }
    }
}
