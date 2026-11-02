package io.github.dirtyredz.evileyeessentials.integration.settings;
import io.github.dirtyredz.evileyeessentials.config.*;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.*;
import net.neoforged.fml.event.lifecycle.InterModEnqueueEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import java.util.*;
import java.util.function.*;

/** Optional contribution only: Tweaks owns transport, permissions, revisions and persistence. */
public final class EssentialsSettingsProvider {
    private static final com.google.gson.JsonObject METADATA=metadata();
    private static volatile Map<String,Object> effective=Map.of();
    private EssentialsSettingsProvider(){}
    private static com.google.gson.JsonObject metadata(){
        try(var stream=EssentialsSettingsProvider.class.getResourceAsStream("/assets/evileye_essentials/settings/metadata.json")){
            if(stream==null)return new com.google.gson.JsonObject();
            return com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
    }
    public static Map<String,Object> effectiveValues(){return effective;}
    public static void register(IEventBus bus){
        bus.addListener(InterModEnqueueEvent.class,EssentialsSettingsProvider::enqueue);
        NeoForge.EVENT_BUS.addListener(ServerStartingEvent.class,event->captureImport());
    }
    public static String activation(String path){
        if(METADATA.has(path))return METADATA.get(path).getAsString();
        if(path.endsWith(".enabled")||path.equals("teleportation.rtp.minDistance")||path.equals("teleportation.rtp.maxDistance")
                ||path.equals("import.ftbOnServerStart"))return "Needs server/world restart; reconnecting is insufficient";
        return "Server-only: next decision; existing warmups retain duration; permission providers may override";
    }
    public static void captureCommands(){
        if(!EssentialsConfig.SPEC.isLoaded())return;
        Map<String,Object> captured=new LinkedHashMap<>();
        if(effective.containsKey("import.ftbOnServerStart"))captured.put("import.ftbOnServerStart",effective.get("import.ftbOnServerStart"));
        visit(EssentialsConfig.SPEC.getValues(),captured,false);
        effective=Map.copyOf(captured);
    }
    private static void captureImport(){
        Map<String,Object> captured=new LinkedHashMap<>(effective);
        if(EssentialsConfig.SPEC.isLoaded())visit(EssentialsConfig.SPEC.getValues(),captured,true);
        effective=Map.copyOf(captured);
    }
    private static void visit(UnmodifiableConfig node,Map<String,Object> captured,boolean startup){
        for(Object value:node.valueMap().values()){
            if(value instanceof ModConfigSpec.ConfigValue<?> leaf){
                String path=String.join(".",leaf.getPath());
                if(startup?path.equals("import.ftbOnServerStart"):path.endsWith(".enabled")
                        ||path.equals("teleportation.rtp.minDistance")||path.equals("teleportation.rtp.maxDistance"))
                    captured.put(path,leaf.get());
            }else if(value instanceof UnmodifiableConfig child)visit(child,captured,startup);
        }
    }
    private static void enqueue(InterModEnqueueEvent event){
        if(!ModList.get().isLoaded("evileye_tweaks"))return;
        Map<String,Object> provider=Map.of("spec",EssentialsConfig.SPEC,
            "validate",(Function<Map<String,Object>,String>)EssentialsSettingsValidation::validate,
            "activation",(Function<String,String>)EssentialsSettingsProvider::activation,
            "reconcile",(Runnable)EssentialsConfig::reload,
            "effective",(Supplier<Map<String,Object>>)()->effective);
        InterModComms.sendTo("evileye_tweaks","settings_provider_v1",()->provider);
    }
}
