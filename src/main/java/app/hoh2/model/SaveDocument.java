package app.hoh2.model;

import java.util.*;

public final class SaveDocument {
    private final String fileName,profile;
    private final int version;
    private final byte[] original,header;
    private final boolean checksumValid;
    private final SaveBlock town;
    private final List<Hero> heroes;
    public SaveDocument(String fileName,String profile,int version,byte[] original,byte[] header,
                        boolean checksumValid,SaveBlock town,List<Hero> heroes) {
        this.fileName=fileName; this.profile=profile; this.version=version; this.original=original.clone();
        this.header=header.clone(); this.checksumValid=checksumValid; this.town=town; this.heroes=List.copyOf(heroes);
    }
    public String fileName() { return fileName; }
    public String profile() { return profile; }
    public int version() { return version; }
    public byte[] original() { return original.clone(); }
    public byte[] header() { return header.clone(); }
    public boolean checksumValid() { return checksumValid; }
    public SaveBlock town() { return town; }
    public List<Hero> heroes() { return heroes; }
    public List<SaveBlock> blocks() {
        List<SaveBlock> result=new ArrayList<>(); result.add(town); heroes.forEach(h->result.add(h.data())); return result;
    }
    public SaveBlock block(int index) {
        if(index<0 || index>heroes.size()) throw new IllegalArgumentException("區塊索引超出範圍.");
        return index==0?town:heroes.get(index-1).data();
    }
    public int changeCount() { return blocks().stream().mapToInt(SaveBlock::changeCount).sum(); }
}
