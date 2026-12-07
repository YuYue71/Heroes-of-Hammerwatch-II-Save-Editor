package app.hoh2.model;

import app.hoh2.format.FormatException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class ValueNode {
    private final int tag, start, end;
    private final ValueKind kind;
    private final Object value;
    public ValueNode(int tag, int start, int end, ValueKind kind, Object value) {
        this.tag=tag; this.start=start; this.end=end; this.kind=kind; this.value=value;
    }
    public int tag() { return tag; }
    public int start() { return start; }
    public int end() { return end; }
    public ValueKind kind() { return kind; }
    public Object value() { return value; }
    @SuppressWarnings("unchecked") public Map<String,ValueNode> members() { return (Map<String,ValueNode>)value; }
    @SuppressWarnings("unchecked") public List<ValueNode> elements() { return (List<ValueNode>)value; }
    public ValueNode child(String key) {
        ValueNode result;
        if (kind == ValueKind.OBJECT) result=members().get(key);
        else if (kind == ValueKind.ARRAY) {
            int i;
            try { i=Integer.parseInt(key); } catch(NumberFormatException e) { throw new FormatException("陣列索引有誤."); }
            if (i<0 || i>=elements().size()) throw new FormatException("陣列索引超出範圍.");
            result=elements().get(i);
        } else throw new FormatException("此節點沒有子欄位.");
        if (result==null) throw new FormatException("找不到欄位: "+key);
        return result;
    }
    public ValueNode at(List<String> path) {
        ValueNode result=this;
        for(String part:path) result=result.child(part);
        return result;
    }
    public Object parseInput(String text) {
        try {
            return switch(kind) {
                case INT32 -> Integer.valueOf(text.trim().replace(",",""));
                case INT64 -> Long.valueOf(text.trim().replace(",",""));
                case FLOAT32 -> {
                    float f=Float.parseFloat(text.trim());
                    if(!Float.isFinite(f)) throw new IllegalArgumentException("數值必須是有限數字.");
                    yield f;
                }
                case FLOAT64 -> {
                    double d=Double.parseDouble(text.trim());
                    if(!Double.isFinite(d)) throw new IllegalArgumentException("數值必須是有限數字.");
                    yield d;
                }
                case BOOLEAN -> {
                    if(!text.equals("true") && !text.equals("false")) throw new IllegalArgumentException("請使用 true 或 false.");
                    yield Boolean.valueOf(text);
                }
                case STRING -> {
                    if(text.indexOf(0)>=0 || text.getBytes(StandardCharsets.UTF_8).length>4096)
                        throw new IllegalArgumentException("字串過長或含有 NUL 字元.");
                    yield text;
                }
                default -> throw new IllegalArgumentException("此型別僅供檢視.");
            };
        } catch(NumberFormatException exception) { throw new IllegalArgumentException("請輸入符合 "+kind+" 範圍的十進位數值."); }
    }
    public byte[] encode(Object updated) {
        ByteBuffer b=ByteBuffer.allocate(9).order(ByteOrder.LITTLE_ENDIAN);
        return switch(kind) {
            case INT32 -> Arrays.copyOf(b.put((byte)5).putInt((Integer)updated).array(),5);
            case INT64 -> b.put((byte)11).putLong((Long)updated).array();
            case FLOAT32 -> Arrays.copyOf(b.put((byte)4).putFloat((Float)updated).array(),5);
            case FLOAT64 -> b.put((byte)3).putDouble((Double)updated).array();
            case BOOLEAN -> new byte[]{(byte)((Boolean)updated?103:104)};
            case STRING -> {
                byte[] utf8=((String)updated).getBytes(StandardCharsets.UTF_8);
                byte[] result=new byte[utf8.length+2]; result[0]=6;
                System.arraycopy(utf8,0,result,1,utf8.length); yield result;
            }
            default -> throw new IllegalArgumentException("此型別不能修改.");
        };
    }
    public String display(Object v) {
        if(v==null) return "null";
        if(v instanceof byte[] bytes) return "<binary: "+bytes.length+" bytes>";
        if(v instanceof float[] values) return Arrays.toString(values);
        return String.valueOf(v);
    }
}
