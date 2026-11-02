package io.github.dirtyredz.evileyeessentials.config;
import java.util.Map;
public final class EssentialsSettingsValidation {
    private EssentialsSettingsValidation(){}
    public static String validate(Map<String,Object> proposed){
        Object min=proposed.get("teleportation.rtp.minDistance"),max=proposed.get("teleportation.rtp.maxDistance");
        if(!(min instanceof Integer low)||!(max instanceof Integer high))return "RTP distances must be integers";
        return low<=high?"":"RTP minimum must not exceed maximum";
    }
}

