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
    public ValueNode root() { return root; }
    public byte[] originalRaw() { return raw.clone(); }
    public byte[] originalPacked() { return originalPacked.clone(); }
    public int changeCount() { return edits.size(); }
    public Object value(List<String> path) { return edits.getOrDefault(path,root.at(path).value()); }
    public void set(List<String> path,String text) {
        List<String> key=List.copyOf(path); ValueNode n=root.at(key); Object v=n.parseInput(text);
        n.encode(v);
        if(Objects.equals(v,n.value())) edits.remove(key); else edits.put(key,v);
    }
    public void revert(List<String> path) { edits.remove(path); }
    public void clear() { edits.clear(); }
    public List<Change> changes() {
        return edits.entrySet().stream().map(e->{ValueNode n=root.at(e.getKey());
            return new Change(e.getKey(),n.display(n.value()),n.display(e.getValue()));}).toList();
    }
    public List<Leaf> leaves() {
        List<Leaf> result=new ArrayList<>(); collect(root,List.of(),result); return result;
    }
    private void collect(ValueNode n,List<String> path,List<Leaf> output) {
        if(n.kind()==ValueKind.OBJECT) {
            n.members().forEach((k,v)->collect(v,append(path,k),output));
        } else if(n.kind()==ValueKind.ARRAY) {
            for(int i=0;i<n.elements().size();i++) collect(n.elements().get(i),append(path,Integer.toString(i)),output);
        } else output.add(new Leaf(path,n,n.display(value(path)),edits.containsKey(path)));
    }
    private List<String> append(List<String> path,String key) {
        List<String> result=new ArrayList<>(path); result.add(key); return List.copyOf(result);
    }
    public byte[] editedRaw() {
        if(!present) return new byte[0];
        record Patch(int start,int end,byte[] data) {}
        List<Patch> patches=edits.entrySet().stream().map(e->{ValueNode n=root.at(e.getKey());
            return new Patch(n.start(),n.end(),n.encode(e.getValue()));})
            .sorted(Comparator.comparingInt(Patch::start)).toList();
        ByteArrayOutputStream out=new ByteArrayOutputStream(); int position=0;
        for(Patch patch:patches) {
            if(patch.start()<position) throw new FormatException("修改範圍重疊.");
            out.write(raw,position,patch.start()-position); out.writeBytes(patch.data()); position=patch.end();
        }
        out.write(raw,position,raw.length-position);
        byte[] result=out.toByteArray(); values.decode(result); return result;
    }
    public byte[] pack() {
        if(edits.isEmpty()) return originalPacked();
        byte[] result=editedRaw(), compressed=compression.compress(result);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        out.writeBytes(ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putInt(result.length).putInt(compressed.length).array());
        out.writeBytes(compressed); return out.toByteArray();
    }
}
