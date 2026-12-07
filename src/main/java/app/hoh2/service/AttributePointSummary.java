package app.hoh2.service;

import app.hoh2.model.SaveBlock;
import app.hoh2.model.ValueKind;
import java.util.*;

/** Separates allocated points, bonus points and the game's calculated remaining pool. */
public final class AttributePointSummary {
    private static final List<String> ALLOCATED=List.of("picked-str","picked-dex","picked-int","picked-foc","picked-vit");
    private final LocalGameRules rules;
    public AttributePointSummary(LocalGameRules rules) {this.rules=rules;}
    public Map<String,Object> summarize(SaveBlock data,SaveBlock town) {
        List<String> required=new ArrayList<>(ALLOCATED); required.addAll(List.of("level","bonus-stats"));
        for(String key:required)
            if(!data.root().members().containsKey(key) || data.root().child(key).kind()!=ValueKind.INT32)
                return Map.of("available",false);
        long level=number(data,"level"),bonus=number(data,"bonus-stats"),allocated=0;
        for(String key:ALLOCATED) allocated+=number(data,key);
        long earned=(level-1)*rules.statsPerLevel();
        OptionalLong reward=rules.accomplishmentPoints(town);
        Map<String,Object> result=new LinkedHashMap<>(Map.of("available",true,"earnedFromLevel",Long.toString(earned),"bonus",Long.toString(bonus),
            "allocated",Long.toString(allocated),"baseRemaining",Long.toString(earned+bonus-allocated),
            "statsPerLevel",rules.statsPerLevel(),"includesAccomplishmentRewards",reward.isPresent()));
        result.put("accomplishment",reward.isPresent()?Long.toString(reward.getAsLong()):"");
        result.put("remaining",Long.toString(earned+bonus-allocated+reward.orElse(0)));
        result.put("rulesLoaded",rules.loaded());return result;
    }
    private long number(SaveBlock data,String key) {return ((Number)data.value(List.of(key))).longValue();}
}
