package app.hoh2.format;

import app.hoh2.model.*;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

public final class HpsSaveCodec {
    public static final int MAX_FILE=32*1024*1024;
    private final CompressionCodec compression;
    private final SValueCodec values;
    public HpsSaveCodec(CompressionCodec compression,SValueCodec values) {
        this.compression=compression; this.values=values;
    }
    public SaveDocument read(byte[] data,String name) {
        if(data.length>MAX_FILE) throw new FormatException("檔案過大.");
        BinaryReader r=new BinaryReader(data);
        if(!Arrays.equals(r.readBytes(4),"H2SV".getBytes(StandardCharsets.US_ASCII))) throw new FormatException("不是 H2SV 存檔.");
        int version=r.readInt(); String profile="";
        if(version==4) {
            r.readBytes(8); profile=r.readCString(); int flags=r.readUnsignedShort();
            r.readBytes((flags>>>1)*4);
            int extraLength=r.readInt();
            if(extraLength!=0) {
                if(extraLength<0 || extraLength>MAX_FILE) throw new FormatException("擴充資料長度異常.");
                r.readBytes(r.readInt());
            }
        } else if(version==3) {
            r.readBytes(8);
        } else if(version!=2) throw new FormatException("目前只支援已驗證的 v2/v3/v4 格式, 此檔為 v"+version+".");
        byte[] header=r.slice(0,r.position()); long[] budget={0};
        SaveBlock town=readBlock(r,budget); int count=r.readInt();
        if(count<0 || count>1000) throw new FormatException("角色數量異常.");
        List<Hero> heroes=new ArrayList<>();
        for(int i=0;i<count;i++) {
            long id=Integer.toUnsignedLong(r.readInt()); SaveBlock block=readBlock(r,budget);
            heroes.add(new Hero(id,block,readRun(r,budget)));
        }
        if(r.remaining()!=4) throw new FormatException("發現未辨識的尾端資料.");
        byte[] checksum=r.readBytes(4);
        boolean valid=Arrays.equals(checksum,checksum(Arrays.copyOf(data,data.length-4)));
        return new SaveDocument(name,profile,version,data,header,valid,town,heroes);
    }
    private SaveBlock readBlock(BinaryReader r,long[] budget) {
        int start=r.position(), rawLength=r.readInt();
        if(rawLength==0) return SaveBlock.absent(compression,values);
        int packedLength=r.readInt();
        budget[0]+=rawLength;
        if(rawLength<1 || rawLength>MAX_FILE || budget[0]>128L*1024*1024) throw new FormatException("解壓縮資料過大.");
        byte[] raw=packedLength==0?r.readBytes(rawLength):compression.decompress(r.readBytes(packedLength),rawLength);
        return new SaveBlock(raw,r.slice(start,r.position()),compression,values);
    }
    private RunSnapshot readRun(BinaryReader r,long[] budget) {
        int start=r.position(),flag=r.readInt();
        if(flag==0) return RunSnapshot.absent();
        if(flag!=1) throw new FormatException("尚未支援的冒險區段標記: "+flag+".");
        String scene=r.readCString();
        readOpaqueBlock(r,budget);
        readOpaqueBlock(r,budget);
        String levelPath=r.readCString();
        r.readBytes(8);
        return new RunSnapshot(r.slice(start,r.position()),scene,levelPath,true);
    }
    private void readOpaqueBlock(BinaryReader r,long[] budget) {
        int rawLength=r.readInt();
        if(rawLength==0) return;
        budget[0]+=rawLength;
        if(rawLength<1 || rawLength>MAX_FILE || budget[0]>128L*1024*1024)
            throw new FormatException("冒險區段解壓縮資料過大.");
        int compressedLength=r.readInt();
        if(compressedLength==0) r.readBytes(rawLength);
        else compression.decompress(r.readBytes(compressedLength),rawLength);
    }
    public byte[] write(SaveDocument document) {
        if(!document.checksumValid()) throw new FormatException("來源校驗碼不符, 只允許檢視.");
        if(document.changeCount()==0) return document.original();
        ByteArrayOutputStream out=new ByteArrayOutputStream(); out.writeBytes(document.header());
        out.writeBytes(document.town().pack()); out.writeBytes(intBytes(document.heroes().size()));
        for(Hero hero:document.heroes()) {
            out.writeBytes(intBytes((int)hero.id())); out.writeBytes(hero.data().pack()); out.writeBytes(hero.run().original());
        }
        out.writeBytes(checksum(out.toByteArray())); byte[] result=out.toByteArray();
        SaveDocument reread=read(result,document.fileName());
        if(!reread.checksumValid()) throw new FormatException("輸出校驗碼驗證失敗.");
        List<SaveBlock> a=document.blocks(), b=reread.blocks();
        for(int i=0;i<a.size();i++) if(!Arrays.equals(a.get(i).editedRaw(),b.get(i).originalRaw()))
            throw new FormatException("輸出重新讀取驗證失敗.");
        for(int i=0;i<document.heroes().size();i++)
            if(!Arrays.equals(document.heroes().get(i).run().original(),reread.heroes().get(i).run().original()))
                throw new FormatException("冒險資料保留驗證失敗.");
        return result;
    }
    private byte[] intBytes(int n) { return ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(n).array(); }
    private byte[] checksum(byte[] input) {
        try { return Arrays.copyOf(MessageDigest.getInstance("MD5").digest(input),4); }
        catch(NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
