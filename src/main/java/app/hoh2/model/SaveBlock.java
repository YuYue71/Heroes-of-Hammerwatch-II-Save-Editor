package app.hoh2.model;

import app.hoh2.format.*;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.*;

public final class SaveBlock {
    public record Leaf(List<String> path,ValueNode node,String value,boolean changed) {}
    public record Change(List<String> path,String before,String after) {}
    private final byte[] raw,originalPacked;
    private final ValueNode root;
    private final CompressionCodec compression;
    private final SValueCodec values;
    private final boolean present;
    private final Map<List<String>,Object> edits=new LinkedHashMap<>();
    private final Map<List<String>,byte[]> replacements=new LinkedHashMap<>();
    private ValueNode currentRoot;

    public SaveBlock(byte[] raw,byte[] originalPacked,CompressionCodec compression,SValueCodec values) {
        this(raw,originalPacked,compression,values,true);
    }
    private SaveBlock(byte[] raw,byte[] originalPacked,CompressionCodec compression,SValueCodec values,boolean present) {
        this.raw=raw.clone(); this.originalPacked=originalPacked.clone();
        this.compression=compression; this.values=values; this.present=present;
        root=present?values.decode(raw):new ValueNode(102,0,0,ValueKind.OBJECT,Map.of());
    }
    public static SaveBlock absent(CompressionCodec compression,SValueCodec values) {
        return new SaveBlock(new byte[0],new byte[4],compression,values,false);
    }
    public boolean present() { return present; }
    public ValueNode root() { if(currentRoot==null) currentRoot=edits.isEmpty()&&replacements.isEmpty()?root:values.decode(editedRaw()); return currentRoot; }
    public byte[] originalRaw() { return raw.clone(); }
    public byte[] originalPacked() { return originalPacked.clone(); }
    public int changeCount() { return edits.size()+replacements.size(); }
    public Object value(List<String> path) { return root().at(path).value(); }
    public void set(List<String> path,String text) {
        List<String> key=List.copyOf(path); ValueNode n=root().at(key); Object v=n.parseInput(text);
        byte[] encoded=n.encode(v);
        for(List<String> parent:List.copyOf(replacements.keySet())) if(startsWith(key,parent)) {
            ValueNode container=root().at(parent); byte[] data=editedRaw();
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            out.write(data,container.start(),n.start()-container.start());out.writeBytes(encoded);
            out.write(data,n.end(),container.end()-n.end());replaceContainer(parent,out.toByteArray());return;
        }
        if(Objects.equals(v,root.at(key).value())) edits.remove(key); else edits.put(key,v);
        currentRoot=null;
    }
    public void revert(List<String> path) { edits.remove(path); replacements.remove(path);currentRoot=null; }
    public void clear() { edits.clear();replacements.clear();currentRoot=null; }
    private boolean startsWith(List<String> path,List<String> parent) {
        return path.size()>=parent.size()&&path.subList(0,parent.size()).equals(parent);
    }
    public byte[] bytes(List<String> path) {
        ValueNode node=root().at(path);return Arrays.copyOfRange(editedRaw(),node.start(),node.end());
    }
    /** Structural edits replace an existing container; unrelated byte ranges remain untouched. */
    public void replaceContainer(List<String> path,byte[] data) {
        List<String> key=List.copyOf(path);ValueNode original=root.at(key),replacement=values.decodeValue(data);
        if(key.isEmpty() || (original.kind()!=ValueKind.ARRAY&&original.kind()!=ValueKind.OBJECT) || original.kind()!=replacement.kind())
            throw new FormatException("集合修改型別不符.");
        for(List<String> parent:replacements.keySet()) if(!parent.equals(key)&&startsWith(key,parent))
            throw new FormatException("集合修改範圍重疊.");
        Map<List<String>,Object> previousEdits=new LinkedHashMap<>(edits);
        Map<List<String>,byte[]> previousReplacements=new LinkedHashMap<>(replacements);
        ValueNode previousRoot=currentRoot;
        try {
            replacements.keySet().removeIf(p->startsWith(p,key));edits.keySet().removeIf(p->startsWith(p,key));
            if(!Arrays.equals(data,Arrays.copyOfRange(raw,original.start(),original.end()))) replacements.put(key,data.clone());
            currentRoot=null;currentRoot=values.decode(editedRaw());
        } catch(RuntimeException exception) {
            edits.clear();edits.putAll(previousEdits);replacements.clear();replacements.putAll(previousReplacements);
            currentRoot=previousRoot;throw exception;
        }
    }
    private String summary(ValueNode n) {
        if(n.kind()==ValueKind.ARRAY) {
            List<ValueNode> a=n.elements();
            return "ARRAY ("+a.size()+") "+a.subList(Math.max(0,a.size()-2),a.size()).stream().map(this::preview).toList();
        }
        return "OBJECT ("+n.members().size()+")";
    }
    private String preview(ValueNode n) {
        if(n.kind()==ValueKind.ARRAY)return n.elements().stream().limit(5).map(v->v.display(v.value())).toList()+" ...";
        if(n.kind()==ValueKind.OBJECT)return n.members().keySet().toString();
        return n.display(n.value());
    }
    public List<Change> changes() {
        List<Change> result=new ArrayList<>(edits.entrySet().stream().map(e->{ValueNode n=root.at(e.getKey());
            return new Change(e.getKey(),n.display(n.value()),n.display(e.getValue()));}).toList());
        replacements.forEach((p,b)->result.add(new Change(p,summary(root.at(p)),summary(values.decodeValue(b)))));
        return result;
    }
    public List<Leaf> leaves() {
        List<Leaf> result=new ArrayList<>(); collect(root(),List.of(),result); return result;
    }
    private void collect(ValueNode n,List<String> path,List<Leaf> output) {
        if(n.kind()==ValueKind.OBJECT) {
            n.members().forEach((k,v)->collect(v,append(path,k),output));
        } else if(n.kind()==ValueKind.ARRAY) {
            for(int i=0;i<n.elements().size();i++) collect(n.elements().get(i),append(path,Integer.toString(i)),output);
        } else output.add(new Leaf(path,n,n.display(n.value()),edits.containsKey(path)||replacements.keySet().stream().anyMatch(p->startsWith(path,p))));
    }
    private List<String> append(List<String> path,String key) {
        List<String> result=new ArrayList<>(path); result.add(key); return List.copyOf(result);
    }
    public byte[] editedRaw() {
        if(!present) return new byte[0];
        record Patch(int start,int end,byte[] data) {}
        List<Patch> patches=new ArrayList<>(edits.entrySet().stream().map(e->{ValueNode n=root.at(e.getKey());
            return new Patch(n.start(),n.end(),n.encode(e.getValue()));})
            .toList());
        replacements.forEach((p,b)->{ValueNode n=root.at(p);patches.add(new Patch(n.start(),n.end(),b));});
        patches.sort(Comparator.comparingInt(Patch::start));
        ByteArrayOutputStream out=new ByteArrayOutputStream(); int position=0;
        for(Patch patch:patches) {
            if(patch.start()<position) throw new FormatException("修改範圍重疊.");
            out.write(raw,position,patch.start()-position); out.writeBytes(patch.data()); position=patch.end();
        }
        out.write(raw,position,raw.length-position);
        byte[] result=out.toByteArray(); values.decode(result); return result;
    }
    public byte[] pack() {
        if(edits.isEmpty()&&replacements.isEmpty()) return originalPacked();
        byte[] result=editedRaw(), compressed=compression.compress(result);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        out.writeBytes(ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putInt(result.length).putInt(compressed.length).array());
        out.writeBytes(compressed); return out.toByteArray();
    }
}
