package app.hoh2.model;

/** Adventure data remains opaque and byte-identical; it does not indicate a running game process. */
public final class RunSnapshot {
    private final byte[] original;
    private final String sceneName,levelPath;
    private final boolean present;
    public RunSnapshot(byte[] original,String sceneName,String levelPath,boolean present) {
        this.original=original.clone(); this.sceneName=sceneName; this.levelPath=levelPath; this.present=present;
    }
    public static RunSnapshot absent() { return new RunSnapshot(new byte[4],"","",false); }
    public byte[] original() { return original.clone(); }
    public String sceneName() { return sceneName; }
    public String levelPath() { return levelPath; }
    public boolean present() { return present; }
    public int storedBytes() { return original.length; }
}
