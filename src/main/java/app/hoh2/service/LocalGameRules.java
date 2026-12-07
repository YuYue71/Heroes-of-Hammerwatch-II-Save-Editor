package app.hoh2.service;

import app.hoh2.format.*;
import app.hoh2.model.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;

/** Reads accomplishment thresholds from the installed game, without distributing game assets. */
public final class LocalGameRules {
    private record Reward(long threshold,long attributePoints) {}
    private final Map<String,List<Reward>> rewards;
    private final int statsPerLevel;
    private final boolean loaded;
    private LocalGameRules(Map<String,List<Reward>> rewards,int statsPerLevel,boolean loaded) {
        this.rewards=Map.copyOf(rewards);this.statsPerLevel=statsPerLevel;this.loaded=loaded;
    }
    public static LocalGameRules unavailable() {return new LocalGameRules(Map.of(),3,false);}
    public int statsPerLevel() {return statsPerLevel;}
    public boolean loaded() {return loaded;}
    public static LocalGameRules load(Path gameDirectory) {
        try {
            Path asset=gameDirectory.resolve("res/assets.bin");
            if(Files.size(asset)>512L*1024*1024) return unavailable();
            byte[] archive=Files.readAllBytes(asset); Map<String,List<Reward>> rules=new LinkedHashMap<>();
            String player=new String(resource(archive,"scripts/Data/Player.as"),StandardCharsets.UTF_8);
            Matcher matcher=Pattern.compile("StatsPerLevel\\s*=\\s*(\\d+)").matcher(player);
            if(!matcher.find())return unavailable();
            int perLevel=Integer.parseInt(matcher.group(1));
            DocumentBuilderFactory factory=DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING,true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD,"");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA,"");
            for(String file:List.of("adventuring","combat","economy")) {
                String xml=new String(resource(archive,"tweak/stats/"+file+".sval"),StandardCharsets.UTF_8);
                Document document=factory.newDocumentBuilder().parse(new ByteArrayInputStream(("<root>"+xml+"</root>").getBytes(StandardCharsets.UTF_8)));
                Element rootArray=children(document.getDocumentElement()).stream().filter(e->e.getTagName().equals("array")).findFirst().orElseThrow();
                for(Element stat:children(rootArray)) {
                    String id=field(stat,"id");if(id==null)continue;
                    Element accomplishments=children(stat).stream().filter(e->"accomplishments".equals(e.getAttribute("name"))).findFirst().orElse(null);
                    if(accomplishments==null)continue;
                    List<Reward> list=new ArrayList<>();
                    for(Element step:children(accomplishments))if(step.getTagName().equals("dict")) {
                        String threshold=field(step,"value"),points=field(step,"reward-attrib");
                        if(threshold!=null)list.add(new Reward(Long.parseLong(threshold.trim()),points==null?0:Long.parseLong(points.trim())));
                    }
                    rules.put(id,List.copyOf(list));
                }
            }
            return new LocalGameRules(rules,perLevel,true);
        }catch(Exception e){System.err.println("Local accomplishment rules unavailable: "+e.getMessage());return unavailable();}
    }
    public OptionalLong accomplishmentPoints(SaveBlock town) {
        if(!loaded||!town.present())return OptionalLong.empty();
        ValueNode collection=town.root().members().get("stats-town");
        if(collection==null||collection.kind()!=ValueKind.OBJECT)return OptionalLong.empty();
        ValueNode stats=collection.members().get("stats");
        if(stats==null||stats.kind()!=ValueKind.ARRAY||stats.elements().size()%5!=0)return OptionalLong.empty();
        Map<String,Long> current=new HashMap<>();
        List<ValueNode> entries=stats.elements();
        for(int i=0;i<entries.size();i+=5) {
            if(entries.get(i).kind()!=ValueKind.STRING||!(entries.get(i+2).value() instanceof Number))return OptionalLong.empty();
            String id=String.valueOf(town.value(List.of("stats-town","stats",Integer.toString(i))));
            Object value=town.value(List.of("stats-town","stats",Integer.toString(i+2)));
            current.put(id,((Number)value).longValue());
        }
        long sum=0;
        for(var entry:rewards.entrySet()) {
            long value=current.getOrDefault(entry.getKey(),0L);
            for(Reward reward:entry.getValue()) {
                if(reward.threshold()>value)break;
                sum=Math.addExact(sum,reward.attributePoints());
            }
        }
        return OptionalLong.of(sum);
    }
    private static List<Element> children(Element parent) {
        List<Element> result=new ArrayList<>();
        for(Node node=parent.getFirstChild();node!=null;node=node.getNextSibling())if(node instanceof Element e)result.add(e);
        return result;
    }
    private static String field(Element element,String name) {
        return children(element).stream().filter(e->name.equals(e.getAttribute("name"))).map(Element::getTextContent).findFirst().orElse(null);
    }
    private static byte[] resource(byte[] archive,String name) {
        byte[] needle=name.getBytes(StandardCharsets.UTF_8);
        for(int offset=4;offset<=archive.length-needle.length-9;offset++) {
            if(archive[offset]!=needle[0])continue;
            boolean matches=true;
            for(int j=1;j<needle.length;j++)if(archive[offset+j]!=needle[j]){matches=false;break;}
            if(!matches)continue;
            BinaryReader lengthReader=new BinaryReader(Arrays.copyOfRange(archive,offset-4,offset));
            if(lengthReader.readInt()!=needle.length)continue;
            int position=offset+needle.length+1;
            BinaryReader reader=new BinaryReader(Arrays.copyOfRange(archive,position,position+8));
            int raw=reader.readInt(),compressed=reader.readInt();
            if(raw<1||raw>16*1024*1024)throw new FormatException("本機遊戲規則長度異常.");
            int length=compressed==0?raw:compressed;
            if(length<0 || (long)position+8+length>archive.length)throw new FormatException("本機遊戲規則區段越界.");
            byte[] bytes=Arrays.copyOfRange(archive,position+8,position+8+length);
            return compressed==0?bytes:new Lz4BlockCodec().decompress(bytes,raw);
        }
        throw new FormatException("找不到本機遊戲規則: "+name);
    }
    public static LocalGameRules discover(String[] args,Path applicationLocation) {
        for(int i=0;i+1<args.length;i++)if(args[i].equals("--game-dir"))return load(Path.of(args[i+1]));
        for(Path base:List.of(applicationLocation.toAbsolutePath(),Path.of("").toAbsolutePath())) {
            Path path=Files.isDirectory(base)?base:base.getParent();
            for(int depth=0;path!=null&&depth<12;depth++,path=path.getParent())
                if(Files.isRegularFile(path.resolve("res/assets.bin")))return load(path);
        }
        return unavailable();
    }
}
