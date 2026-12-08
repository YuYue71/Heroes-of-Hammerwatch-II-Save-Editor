package app.hoh2.format;

import app.hoh2.model.*;
import java.util.*;

public final class SValueCodec {
    private static final int MAX_NODES=300000;
    public ValueNode decodeValue(byte[] raw) {
        BinaryReader reader=new BinaryReader(raw);
        ValueNode node=readNode(reader,0,new int[]{0});
        if(reader.remaining()!=0) throw new FormatException("節點尾端資料不符.");
        return node;
    }
    public ValueNode decode(byte[] raw) {
        BinaryReader reader=new BinaryReader(raw);
        ValueNode node=readNode(reader,0,new int[]{0});
        if(reader.remaining()!=0 || node.kind()!=ValueKind.OBJECT)
            throw new FormatException("區塊根節點或尾端資料不符.");
        return node;
    }
    private ValueNode readNode(BinaryReader r,int depth,int[] count) {
        if(depth>64 || ++count[0]>MAX_NODES) throw new FormatException("資料結構超過支援範圍.");
        int start=r.position(), tag=r.readUnsignedByte();
        Object value; ValueKind kind;
        switch(tag) {
            case 1,101 -> {
                int n=tag==101?0:r.readInt(); checkCount(n);
                List<ValueNode> children=new ArrayList<>();
                for(int i=0;i<n;i++) children.add(readNode(r,depth+1,count));
                kind=ValueKind.ARRAY; value=List.copyOf(children);
            }
            case 2,102 -> {
                int n=tag==102?0:r.readInt(); checkCount(n);
                Map<String,ValueNode> children=new LinkedHashMap<>();
                for(int i=0;i<n;i++) {
                    String key=r.readCString();
                    if(children.containsKey(key)) throw new FormatException("發現重複欄位, 停止處理.");
                    children.put(key,readNode(r,depth+1,count));
                }
                kind=ValueKind.OBJECT; value=Collections.unmodifiableMap(children);
            }
            case 3 -> { kind=ValueKind.FLOAT64; value=r.readDouble(); }
            case 4,105 -> { kind=ValueKind.FLOAT32; value=tag==105?0f:r.readFloat(); }
            case 5,110 -> { kind=ValueKind.INT32; value=tag==110?0:r.readInt(); }
            case 6,120 -> { kind=ValueKind.STRING; value=tag==120?"":r.readCString(); }
            case 11,115 -> { kind=ValueKind.INT64; value=tag==115?0L:r.readLong(); }
            case 103,104 -> { kind=ValueKind.BOOLEAN; value=tag==103; }
            case 7 -> { kind=ValueKind.OPAQUE; value=r.readBytes(r.readInt()); }
            case 8,9,10 -> {
                kind=ValueKind.OPAQUE; float[] vector=new float[tag-6];
                for(int i=0;i<vector.length;i++) vector[i]=r.readFloat(); value=vector;
            }
            case 0,100 -> { kind=ValueKind.OPAQUE; value=null; }
            default -> throw new FormatException("尚未支援的資料型別: "+tag+", 區塊偏移 0x"+Integer.toHexString(start)+".");
        }
        return new ValueNode(tag,start,r.position(),kind,value);
    }
    private void checkCount(int n) { if(n<0 || n>200000) throw new FormatException("集合數量異常."); }
}
