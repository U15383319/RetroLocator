package com.cosmos.retrostructurecompass.client;

import com.cosmos.retrostructurecompass.RetroStructureCompassConfig;
import com.cosmos.retrostructurecompass.Tags;
import cpw.mods.fml.client.IModGuiFactory;
import cpw.mods.fml.client.config.GuiConfig;
import cpw.mods.fml.client.config.IConfigElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.common.config.Configuration;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class RetroStructureCompassGuiFactory implements IModGuiFactory {

    @Override
    public void initialize(Minecraft minecraftInstance) {
    }

    @Override
    public Class<? extends GuiScreen> mainConfigGuiClass() {
        return ConfigGui.class;
    }

    @Override
    public Set<RuntimeOptionCategoryElement> runtimeGuiCategories() {
        return null;
    }

    @Override
    public RuntimeOptionGuiHandler getHandlerFor(RuntimeOptionCategoryElement element) {
        return null;
    }

    public static class ConfigGui extends GuiConfig {

        public ConfigGui(GuiScreen parent) {
            super(parent, elements(), Tags.MOD_ID, false, false, Tags.MOD_NAME);
        }

        private static List<IConfigElement> elements() {
            List<IConfigElement> list = new ArrayList<>();
            Configuration config = RetroStructureCompassConfig.getConfig();
            if (config != null) {
                for (String category : config.getCategoryNames()) {
                    if (!category.contains(".")) {
                        list.add(new ConfigElement(config.getCategory(category)));
                    }
                }
            }
            return list;
        }

    }

}
