package com.cosmos.retrolocater.command;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.PredictionStatus;
import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.api.SearchMode;
import com.cosmos.retrolocater.compat.prediction.PredictionConfirmer;
import com.cosmos.retrolocater.compat.prediction.Predictions;
import com.cosmos.retrolocater.locate.BiomeLocator;
import com.cosmos.retrolocater.locate.StructureLocateHandler;
import com.cosmos.retrolocater.locate.StructureQuery;
import com.cosmos.retrolocater.mixin.EntityPlayerMPAccessor;
import com.cosmos.retrolocater.poi.PoiTracker;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.event.ClickEvent;
import net.minecraft.util.text.event.HoverEvent;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.storage.loot.LootTableList;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * /locate like in later versions, keeping the 1.12 form:
 * <pre>
 * /locate &lt;structure&gt;
 * /locate structure &lt;structure&gt; [default|predict|confirm|generated]
 * /locate biome &lt;biome&gt;
 * /locate poi nether_portal|spawner|loot_chest|bee_nest|beehive [mob or loot table]
 * </pre>
 * Replaces CommandLocate's behaviour through MixinCommandLocate, so the command keeps its name, permission level
 * and place in /help. Messages reuse vanilla's translation keys, so clients without this mod still see them in
 * their own language.
 */
public final class LocateCommand {

    public static final String USAGE = "/locate <structure> | /locate structure <structure> [default|predict|confirm|generated] | /locate biome <biome>"
            + " | /locate poi <nether_portal|spawner|loot_chest|bee_nest|beehive> [mob|loot table]";

    private static final String STRUCTURE = "structure";
    private static final String BIOME = "biome";
    private static final String POI = "poi";
    private static final List<String> VANILLA_STRUCTURES = Arrays.asList("Stronghold", "Monument", "Village", "Mansion", "EndCity", "Fortress", "Temple", "Mineshaft");

    private LocateCommand() {
    }

    public static void execute(ICommandSender sender, String[] args) throws CommandException {
        String mode = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        if ((args.length == 2 || args.length == 3) && STRUCTURE.equals(mode)) {
            locateStructure(sender, args[1], args.length == 3 ? searchMode(args[2]) : SearchMode.DEFAULT);
        } else if (args.length == 2 && BIOME.equals(mode)) {
            locateBiome(sender, args[1]);
        } else if ((args.length == 2 || args.length == 3) && POI.equals(mode)) {
            locatePoi(sender, args[1], args.length == 3 ? args[2] : null);
        } else if (args.length == 1 && !STRUCTURE.equals(mode) && !BIOME.equals(mode) && !POI.equals(mode)) {
            locateStructure(sender, args[0], SearchMode.DEFAULT);
        } else {
            throw new WrongUsageException(USAGE);
        }
    }

    private static SearchMode searchMode(String argument) throws WrongUsageException {
        for (SearchMode mode : SearchMode.values()) {
            if (mode.name().equalsIgnoreCase(argument)) {
                return mode;
            }
        }
        throw new WrongUsageException(USAGE);
    }

    private static void locateStructure(ICommandSender sender, String name, SearchMode requested) throws CommandException {
        World world = sender.getEntityWorld();
        if (!(world instanceof WorldServer)) {
            // Vanilla's lookup, which Retro Locator Almanac extends with modded structures
            BlockPos pos = world.findNearestStructure(name, sender.getPosition(), false);
            if (pos == null) {
                throw new CommandException("commands.locate.failure", name);
            }
            sender.sendMessage(located(name, pos));
            return;
        }
        WorldServer server = (WorldServer) world;
        if (requested != SearchMode.DEFAULT && !RetroLocaterAPI.canChooseSearchMode(sender)) {
            ITextComponent ignored = new TextComponentString(isChinese(sender) ? "（服务器没有开放选择搜索方式，已按服务器的设置搜索）"
                    : "(choosing how to search isn't enabled on this server, searching as the server is set up)");
            ignored.getStyle().setColor(TextFormatting.GRAY);
            sender.sendMessage(ignored);
        }
        // Predictions may be settled by generating their chunks first, or left out (compat.searchByReliability)
        SearchMode mode = PredictionConfirmer.effectiveMode(sender, requested);
        boolean later = RetroLocaterAPI.locateStructureConfirmed(server, name, sender.getPosition(), sender, sender, requested,
                (pos, status, ruledOut) -> report(sender, server, name, mode, pos, status, ruledOut));
        if (later) {
            ITextComponent wait = new TextComponentString(isChinese(sender) ? "正在生成预测位置附近的区块来确认，请稍候……"
                    : "Generating the area around the predicted position to see whether it is really there...");
            wait.getStyle().setColor(TextFormatting.GRAY);
            sender.sendMessage(wait);
        }
    }

    private static void report(ICommandSender sender, WorldServer world, String name, SearchMode mode, @Nullable BlockPos pos, PredictionStatus status,
                               int ruledOut) {
        // Plain text in the player's language: clients without this mod have no translations for it
        boolean chinese = isChinese(sender);
        if (pos == null) {
            ITextComponent failure = new TextComponentTranslation("commands.locate.failure", name);
            failure.getStyle().setColor(TextFormatting.RED);
            sender.sendMessage(failure);
            // Not found because the mode kept its predictions to what generated: say so, or it reads like there are none
            Set<Reliability> leftOut = Predictions.tiersLeftOut(world, name, mode);
            if (!leftOut.isEmpty()) {
                List<String> tiers = new ArrayList<>();
                for (Reliability tier : leftOut) {
                    tiers.add(ReliabilityText.tier(tier, chinese));
                }
                ITextComponent hint = new TextComponentString(chinese
                        ? "（它的预测位置没有用上：按这次的搜索方式，可信度" + String.join("、", tiers) + "的只找已生成的）"
                        : "(its predicted positions weren't used: searching this way, " + String.join(", ", tiers) + " reliability only finds generated ones)");
                hint.getStyle().setColor(TextFormatting.GRAY);
                sender.sendMessage(hint);
            }
            return;
        }
        ITextComponent message = located(name, pos);
        if (status == PredictionStatus.UNCONFIRMED) {
            PredictionReliability reliability = RetroLocaterAPI.predictionReliability(world, name, pos);
            String tier = reliability == null ? "" : (chinese ? "；" : "; ") + ReliabilityText.describe(reliability, chinese);
            // Confirming gave up: say so, or it reads like any prediction
            String gaveUp = ruledOut == 0 ? "" : chinese ? "生成确认了 " + ruledOut + " 处预测位置都没有，这是下一个"
                    : "none of the " + ruledOut + " predicted spots checked by generating them had it, this is the next one, ";
            // An exact position is there for sure, it just hasn't generated
            boolean exact = reliability != null && reliability.getReliability() == Reliability.EXACT;
            ITextComponent note = new TextComponentString(exact ? chinese ? "（那里还没生成）" : " (not generated yet)"
                    : chinese ? "（" + gaveUp + "预测位置，那里还没生成，可能不存在" + tier + "）"
                    : " (" + gaveUp + "predicted, not generated yet, may not exist" + tier + ")");
            note.getStyle().setColor(TextFormatting.GRAY);
            message.appendSibling(note);
        }
        sender.sendMessage(message);
    }

    private static boolean isChinese(ICommandSender sender) {
        return sender instanceof EntityPlayerMP && ((EntityPlayerMPAccessor) sender).retrolocater$getLanguage().toLowerCase(Locale.ROOT).startsWith("zh");
    }

    private static void locateBiome(ICommandSender sender, String name) throws CommandException {
        World world = sender.getEntityWorld();
        boolean chinese = isChinese(sender);
        if (!(world instanceof WorldServer)) {
            throw new CommandException(chinese ? "这个命令只能在服务器上用" : "This command only works on the server");
        }
        List<Biome> biomes = BiomeLocator.matchingBiomes(StructureQuery.parse(name));
        if (biomes.isEmpty()) {
            throw new CommandException(chinese ? "没有叫 " + name + " 的生物群系" : "Unknown biome: " + name);
        }
        int radius = RetroLocaterConfig.biomes.searchRadius;
        BlockPos pos = BiomeLocator.locate((WorldServer) world, biomes, sender.getPosition(), radius);
        if (pos == null) {
            throw new CommandException(chinese ? "在 " + radius + " 格内没有找到 " + name : "Could not find " + name + " within " + radius + " blocks");
        }
        sender.sendMessage(located(name, pos));
    }

    /**
     * @param filter a spawner's mob, or a loot chest's loot table
     */
    private static void locatePoi(ICommandSender sender, String typeName, @Nullable String filter) throws CommandException {
        World world = sender.getEntityWorld();
        boolean chinese = isChinese(sender);
        if (!(world instanceof WorldServer)) {
            throw new CommandException(chinese ? "这个命令只能在服务器上用" : "This command only works on the server");
        }
        if (!RetroLocaterConfig.poi.enabled) {
            throw new CommandException(chinese ? "这个服务器没有开启 /locate poi" : "/locate poi is turned off on this server");
        }
        String type = null;
        for (String candidate : PoiTracker.availableTypes()) {
            if (StructureQuery.parse(typeName).matches(candidate)) {
                type = candidate;
            }
        }
        boolean spawner = PoiTracker.SPAWNER.equals(type);
        if (type == null || filter != null && !spawner && !PoiTracker.LOOT_CHEST.equals(type)) {
            throw new WrongUsageException(USAGE);
        }
        if (spawner && filter != null && matching(filter, mobIds()).isEmpty()) {
            throw new CommandException(chinese ? "没有叫 " + filter + " 的生物" : "Unknown mob: " + filter);
        }
        int radius = RetroLocaterConfig.poi.searchRadius;
        // Lootr's containers count as unopened until whoever asks has opened them (anyone, for the console)
        Entity asking = sender.getCommandSenderEntity();
        UUID player = asking instanceof EntityPlayer ? asking.getUniqueID() : null;
        PoiTracker.Found found = PoiTracker.findNearest((WorldServer) world, type, filter, player, sender.getPosition(), radius);
        ITextComponent name = poiName(type, found != null ? found.detail : filter, found != null && found.minecart, chinese);
        if (found == null) {
            ITextComponent failure = new TextComponentString(chinese ? radius + " 格内没有找到" : "No ");
            failure.appendSibling(name).appendText(chinese ? "（只知道装了本模组之后加载过的区域）"
                    : " within " + radius + " blocks (only areas loaded since Retro Locator Almanac was installed are known)");
            failure.getStyle().setColor(TextFormatting.RED);
            sender.sendMessage(failure);
            return;
        }
        BlockPos pos = found.pos;
        String where = pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
        ITextComponent message = new TextComponentString(chinese ? "最近的" : "The nearest ");
        message.appendSibling(name).appendText(chinese ? "在 " + where + "（" + found.distance() + " 格远）"
                : " is at " + where + " (" + found.distance() + " blocks away)");
        String teleport = "/tp @s " + pos.getX() + " " + pos.getY() + " " + pos.getZ();
        message.getStyle()
                .setClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, teleport))
                .setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new TextComponentString(teleport)));
        sender.sendMessage(message);
    }

    /**
     * "nether portal", "spawner" or "spawner (Blaze)", the mob in the reader's own language
     *
     * @param detail the spawner's mob or the loot chest's loot table
     */
    private static ITextComponent poiName(String type, @Nullable String detail, boolean minecart, boolean chinese) {
        if (PoiTracker.NETHER_PORTAL.equals(type)) {
            return new TextComponentString(chinese ? "下界传送门" : "nether portal");
        }
        if (PoiTracker.LOOT_CHEST.equals(type)) {
            String name = minecart ? chinese ? "未开过的运输矿车" : "unopened chest minecart" : chinese ? "未开过的战利品箱" : "unopened loot chest";
            return new TextComponentString(detail == null ? name : chinese ? name + "（" + detail + "）" : name + " (" + detail + ")");
        }
        if (PoiTracker.BEE_NEST.equals(type)) {
            return new TextComponentString(chinese ? "蜂巢" : "bee nest");
        }
        if (PoiTracker.BEEHIVE.equals(type)) {
            return new TextComponentString(chinese ? "蜂箱" : "beehive");
        }
        ITextComponent name = new TextComponentString(chinese ? "刷怪笼" : "spawner");
        String translation = detail == null ? null : EntityList.getTranslationName(new ResourceLocation(detail));
        if (translation != null) {
            name.appendText(chinese ? "（" : " (").appendSibling(new TextComponentTranslation("entity." + translation + ".name"))
                    .appendText(chinese ? "）" : ")");
        } else if (detail != null) {
            name.appendText(chinese ? "（" + detail + "）" : " (" + detail + ")");
        }
        return name;
    }

    private static List<String> mobIds() {
        List<String> ids = new ArrayList<>();
        for (ResourceLocation id : EntityList.getEntityNameList()) {
            ids.add(id.toString());
        }
        return ids;
    }

    /**
     * Vanilla's success message, clickable to suggest a teleport like in later versions
     */
    private static ITextComponent located(String name, BlockPos pos) {
        String teleport = "/tp @s " + pos.getX() + " ~ " + pos.getZ();
        ITextComponent message = new TextComponentTranslation("commands.locate.success", name, pos.getX(), pos.getZ());
        message.getStyle()
                .setClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, teleport))
                .setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new TextComponentString(teleport)));
        return message;
    }

    public static List<String> tabCompletions(ICommandSender sender, String[] args) {
        World world = sender.getEntityWorld();
        if (args.length == 1) {
            List<String> options = new ArrayList<>(Arrays.asList(STRUCTURE, BIOME, POI));
            options.addAll(structureNames(world));
            return matching(args[0], options);
        }
        if (args.length == 2) {
            String mode = args[0].toLowerCase(Locale.ROOT);
            if (STRUCTURE.equals(mode)) {
                return matching(args[1], structureNames(world));
            }
            if (BIOME.equals(mode)) {
                return matching(args[1], BiomeLocator.biomeIds());
            }
            if (POI.equals(mode)) {
                return matching(args[1], PoiTracker.availableTypes());
            }
        }
        if (args.length == 3 && POI.equals(args[0].toLowerCase(Locale.ROOT)) && StructureQuery.parse(args[1]).matches(PoiTracker.SPAWNER)) {
            return matching(args[2], mobIds());
        }
        if (args.length == 3 && POI.equals(args[0].toLowerCase(Locale.ROOT)) && StructureQuery.parse(args[1]).matches(PoiTracker.LOOT_CHEST)) {
            List<String> tables = new ArrayList<>();
            for (ResourceLocation table : LootTableList.getAll()) {
                if (table.getPath().startsWith("chests/")) {
                    tables.add(table.toString());
                }
            }
            return matching(args[2], tables);
        }
        if (args.length == 3 && STRUCTURE.equals(args[0].toLowerCase(Locale.ROOT)) && RetroLocaterAPI.canChooseSearchMode(sender)) {
            List<String> modes = new ArrayList<>();
            for (SearchMode mode : SearchMode.values()) {
                modes.add(mode.name().toLowerCase(Locale.ROOT));
            }
            return matching(args[2], modes);
        }
        return Collections.emptyList();
    }

    private static List<String> structureNames(World world) {
        List<String> names = new ArrayList<>(VANILLA_STRUCTURES);
        if (world instanceof WorldServer) {
            names.addAll(StructureLocateHandler.knownIds((WorldServer) world));
        }
        return names;
    }

    /**
     * Options where the full id or any tail of its path starts with what was typed, so "lav" suggests
     * "biomesoplenty:lavender_fields"
     */
    private static List<String> matching(String typed, Collection<String> options) {
        String normalized = StructureQuery.normalize(typed);
        List<String> result = new ArrayList<>();
        for (String option : options) {
            if (result.contains(option)) {
                continue;
            }
            for (String form : StructureQuery.forms(option)) {
                if (form.startsWith(normalized)) {
                    result.add(option);
                    break;
                }
            }
        }
        return result;
    }

}
