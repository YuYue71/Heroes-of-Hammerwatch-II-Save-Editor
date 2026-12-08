package app.hoh2.service;

import java.util.*;

/** All eleven IDs match the supplied fully allocated save and installed weapon_masteries definitions.
 * HashString matches MurmurHash3 x86_32 with seed 0xf808409c; equipment IDs independently match too.
 */
public final class MasteryCatalog {
    private static final List<Map<String,String>> ENTRIES=List.of(
        entry("-1850636895","maces","鈍器"),entry("-461992833","swords","劍"),
        entry("1598966449","axes","斧"),entry("-1510374857","daggers","匕首"),
        entry("2002085190","shields","盾牌"),entry("443022800","bows","弓"),
        entry("750277656","crossbows","弩"),entry("-482757808","wands","魔杖"),
        entry("-583584052","tomes","法典"),entry("-1326224637","staffs","法杖"),
        entry("1666126449","holy_weapons","神聖武器"));
    private static Map<String,String> entry(String id,String key,String name){return Map.of("id",id,"key",key,"name",name);}
    public static List<Map<String,String>> entries(){return ENTRIES;}
    public static boolean known(String id){return ENTRIES.stream().anyMatch(e->e.get("id").equals(id));}
    public static String name(String id){return ENTRIES.stream().filter(e->e.get("id").equals(id)).map(e->e.get("name")).findFirst().orElse("ID "+id);}
    private MasteryCatalog(){}
}
