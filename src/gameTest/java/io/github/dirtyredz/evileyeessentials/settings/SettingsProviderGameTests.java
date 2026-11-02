package io.github.dirtyredz.evileyeessentials.settings;
import io.github.dirtyredz.evileyeessentials.EvilEyeEssentials;
import io.github.dirtyredz.evileyeessentials.config.EssentialsConfig;
import io.github.dirtyredz.evileyeessentials.integration.settings.EssentialsSettingsProvider;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.common.ModConfigSpec;
import java.util.*;
import static io.github.dirtyredz.evileyeessentials.GameTestFixtures.*;
@GameTestHolder(EvilEyeEssentials.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SettingsProviderGameTests {
    @SuppressWarnings({"unchecked","rawtypes"})
    @GameTest(template=EMPTY,batch="settings_provider")
    public static void savesLiveDefaultsWithoutRebuildingCommands(GameTestHelper helper){
        var spec=EssentialsConfig.SPEC;
        ModConfigSpec.ConfigValue home=spec.getValues().get("teleportation.home.max");
        ModConfigSpec.ConfigValue enabled=spec.getValues().get("teleportation.rtp.enabled");
        ModConfigSpec.ConfigValue maximum=spec.getValues().get("teleportation.rtp.maxDistance");
        ModConfigSpec.ConfigValue startup=spec.getValues().get("import.ftbOnServerStart");
        var before=List.of(home.getRaw(),enabled.getRaw(),maximum.getRaw(),startup.getRaw());
        var captured=EssentialsSettingsProvider.effectiveValues();
        var command=helper.getLevel().getServer().getCommands().getDispatcher().getRoot().getChild("rtp");
        try{
            home.set(17);enabled.set(!(Boolean)before.get(1));maximum.set(29000);startup.set(!(Boolean)before.get(3));spec.save();
            check(EssentialsConfig.settings().maxHomes()==17,"live default not published");
            check(captured.equals(EssentialsSettingsProvider.effectiveValues()),"registration-time effective values changed");
            check(command==helper.getLevel().getServer().getCommands().getDispatcher().getRoot().getChild("rtp"),"command tree rebuilt");
        }finally{
            home.set(before.get(0));enabled.set(before.get(1));maximum.set(before.get(2));startup.set(before.get(3));spec.save();
        }
        helper.succeed();
    }
}
