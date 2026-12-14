package com.cosmos.retrolocater.command;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BlockPos;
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
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.event.ClickEvent;
import net.minecraft.event.HoverEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Brings /locate to Minecraft 1.7.10:
 * <pre>
 * /locate &lt;structure&gt;
 * /locate structure &lt;structure&gt; [default|predict|confirm|generated]
 * /locate biome &lt;biome&gt;
 * /locate poi &lt;nether_portal|spawner|loot_chest&gt; [mob|category]
 * </pre>
 */
public class CommandLocate extends CommandBase {

    public static final String USAGE = "/locate <structure> | /locate structure <structure> [default|predict|confirm|generated]"
            + " | /locate biome <biome> | /locate poi <nether_portal|spawner|loot_chest> [mob|category]";

    private static final String STRUCTURE = "structure";
    private static final String BIOME = "biome";
    private static final String POI = "poi";
    private static final List<String> VANILLA_STRUCTURES = Arrays.asList("Stronghold", "Village", "Fortress", "Temple", "Mineshaft");

    @Override
    public String getCommandName() {
        return "locate";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return USAGE;
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        String mode = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        if ((args.length == 2 || args.length == 3) && STRUCTURE.equals(mode)) {
            locateStructure(sender, args[1], args.length == 3 ? parseSearchMode(args[2]) : SearchMode.DEFAULT);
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

    private static SearchMode parseSearchMode(String argument) {
        for (SearchMode mode : SearchMode.values()) {
            if (mode.name().equalsIgnoreCase(argument)) {
                return mode;
            }
        }
        throw new WrongUsageException(USAGE);
    }

    private static void locateStructure(ICommandSender sender, String name, SearchMode requested) {
        World world = sender.getEntityWorld();
        boolean chinese = isChinese(sender);
        if (!(world instanceof WorldServer)) {
            throw new CommandException(chinese ? "这个命令只能在服务器上用" : "This command only works on the server");
        }
        WorldServer server = (WorldServer) world;
        if (requested != SearchMode.DEFAULT && !RetroLocaterAPI.canChooseSearchMode(sender)) {
            IChatComponent ignored = new ChatComponentText(chinese
                    ? "（服务器没有开放选择搜索方式，已按服务器的设置搜索）"
                    : "(choosing how to search isn't enabled on this server, searching as the server is set up)");
            ignored.getChatStyle().setColor(EnumChatFormatting.GRAY);
            sender.addChatMessage(ignored);
        }
        SearchMode mode = PredictionConfirmer.effectiveMode(sender, requested);
        BlockPos origin = BlockPos.from(sender.getPlayerCoordinates());
        boolean later = RetroLocaterAPI.locateStructureConfirmed(server, name, origin, sender, sender, requested,
                (pos, status, ruledOut) -> reportStructure(sender, server, name, mode, origin, pos, status, ruledOut));
        if (later) {
            IChatComponent wait = new ChatComponentText(chinese
                    ? "正在生成预测位置附近的区块来确认，请稍候……"
                    : "Generating the area around the predicted position to see whether it is really there...");
            wait.getChatStyle().setColor(EnumChatFormatting.GRAY);
            sender.addChatMessage(wait);
        }
    }

    private static void reportStructure(ICommandSender sender, WorldServer world, String name, SearchMode mode, BlockPos origin,
                                        @Nullable BlockPos pos, PredictionStatus status, int ruledOut) {
        boolean chinese = isChinese(sender);
        if (pos == null) {
            IChatComponent failure = new ChatComponentText(chinese
                    ? "找不到附近的 " + name + " 结构"
                    : "Could not locate any " + name + " feature");
            failure.getChatStyle().setColor(EnumChatFormatting.RED);
            sender.addChatMessage(failure);
            Set<Reliability> leftOut = Predictions.tiersLeftOut(world, name, mode);
            if (!leftOut.isEmpty()) {
                List<String> tiers = new ArrayList<>();
                for (Reliability tier : leftOut) {
                    tiers.add(ReliabilityText.tier(tier, chinese));
                }
                IChatComponent hint = new ChatComponentText(chinese
                        ? "（它的预测位置没有用上：按这次的搜索方式，可信度" + String.join("、", tiers) + "的只找已生成的）"
                        : "(its predicted positions weren't used: searching this way, " + String.join(", ", tiers) + " reliability only finds generated ones)");
                hint.getChatStyle().setColor(EnumChatFormatting.GRAY);
                sender.addChatMessage(hint);
            }
            return;
        }
        IChatComponent message = located(sender, name, pos, origin, chinese);
        if (status == PredictionStatus.UNCONFIRMED) {
            PredictionReliability reliability = RetroLocaterAPI.predictionReliability(world, name, pos);
            String tier = reliability == null ? "" : (chinese ? "；" : "; ") + ReliabilityText.describe(reliability, chinese);
            String gaveUp = ruledOut == 0 ? "" : chinese ? "生成确认了 " + ruledOut + " 处预测位置都没有，这是下一个"
                    : "none of the " + ruledOut + " predicted spots checked by generating them had it, this is the next one, ";
            boolean exact = reliability != null && reliability.getReliability() == Reliability.EXACT;
            IChatComponent note = new ChatComponentText(exact ? chinese ? "（那里还没生成）" : " (not generated yet)"
                    : chinese ? "（" + gaveUp + "预测位置，那里还没生成，可能不存在" + tier + "）"
                    : " (" + gaveUp + "predicted, not generated yet, may not exist" + tier + ")");
            note.getChatStyle().setColor(EnumChatFormatting.GRAY);
            message.appendSibling(note);
        }
        sender.addChatMessage(message);
    }

    private static void locateBiome(ICommandSender sender, String name) {
        World world = sender.getEntityWorld();
        boolean chinese = isChinese(sender);
        if (!(world instanceof WorldServer)) {
            throw new CommandException(chinese ? "这个命令只能在服务器上用" : "This command only works on the server");
        }
        List<BiomeGenBase> biomes = BiomeLocator.matchingBiomes(StructureQuery.parse(name));
        if (biomes.isEmpty()) {
            throw new CommandException(chinese ? "没有叫 " + name + " 的生物群系" : "Unknown biome: " + name);
        }
        int radius = RetroLocaterConfig.biomes.searchRadius;
        BlockPos origin = BlockPos.from(sender.getPlayerCoordinates());
        BlockPos pos = BiomeLocator.locate((WorldServer) world, biomes, origin, radius);
        if (pos == null) {
            throw new CommandException(chinese ? "在 " + radius + " 格内没有找到 " + name : "Could not find " + name + " within " + radius + " blocks");
        }
        sender.addChatMessage(located(sender, name, pos, origin, chinese));
    }

    private static void locatePoi(ICommandSender sender, String typeName, @Nullable String filter) {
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
        BlockPos origin = BlockPos.from(sender.getPlayerCoordinates());
        PoiTracker.Found found = PoiTracker.findNearest((WorldServer) world, type, filter, origin, radius);
        IChatComponent name = poiName(type, found != null ? found.detail : filter, found != null && found.minecart, chinese);
        if (found == null) {
            String note = PoiTracker.LOOT_CHEST.equals(type)
                    ? (chinese ? "（战利品箱只追踪装了本模组之后新生成的区块）" : " (loot chests are only tracked in chunks generated since Retro Locator Almanac was installed)")
                    : (chinese ? "（只知道装了本模组之后加载过的区域）" : " (only areas loaded since Retro Locator Almanac was installed are known)");
            IChatComponent failure = new ChatComponentText(chinese ? radius + " 格内没有找到" : "No ");
            failure.appendSibling(name).appendText(chinese ? note : " within " + radius + " blocks" + note);
            failure.getChatStyle().setColor(EnumChatFormatting.RED);
            sender.addChatMessage(failure);
            return;
        }
        BlockPos pos = found.pos;
        String where = pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
        IChatComponent message = new ChatComponentText(chinese ? "最近的" : "The nearest ");
        message.appendSibling(name).appendText(chinese ? "在 " + where + "（" + found.distance() + " 格远）"
                : " is at " + where + " (" + found.distance() + " blocks away)");
        String teleport = teleportCommand(sender, pos.getX(), String.valueOf(pos.getY()), pos.getZ());
        message.getChatStyle()
                .setChatClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, teleport))
                .setChatHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new ChatComponentText(teleport)));
        sender.addChatMessage(message);
    }

    private static IChatComponent poiName(String type, @Nullable String detail, boolean minecart, boolean chinese) {
        if (PoiTracker.NETHER_PORTAL.equals(type)) {
            return new ChatComponentText(chinese ? "下界传送门" : "nether portal");
        }
        if (PoiTracker.LOOT_CHEST.equals(type)) {
            String name = minecart
                    ? (chinese ? "未开过的运输矿车" : "unopened chest minecart")
                    : (chinese ? "未开过的战利品箱" : "unopened loot chest");
            return new ChatComponentText(detail == null ? name : chinese ? name + "（" + detail + "）" : name + " (" + detail + ")");
        }
        IChatComponent name = new ChatComponentText(chinese ? "刷怪笼" : "spawner");
        if (detail != null && !detail.isEmpty()) {
            if (EntityList.stringToClassMapping.containsKey(detail)) {
                name.appendText(chinese ? "（" : " (")
                        .appendSibling(new ChatComponentTranslation("entity." + detail + ".name"))
                        .appendText(chinese ? "）" : ")");
            } else {
                name.appendText(chinese ? "（" + detail + "）" : " (" + detail + ")");
            }
        }
        return name;
    }

    private static IChatComponent located(ICommandSender sender, String name, BlockPos pos, BlockPos origin, boolean chinese) {
        long dx = (long) pos.getX() - origin.getX();
        long dz = (long) pos.getZ() - origin.getZ();
        int distance = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
        String teleport = teleportCommand(sender, pos.getX(), "~", pos.getZ());
        IChatComponent message = new ChatComponentText(chinese
                ? "最近的 " + name + " 位于 [" + pos.getX() + ", ~, " + pos.getZ() + "]（" + distance + " 格远）"
                : "The nearest " + name + " is at [" + pos.getX() + ", ~, " + pos.getZ() + "] (" + distance + " blocks away)");
        message.getChatStyle()
                .setChatClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, teleport))
                .setChatHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new ChatComponentText(teleport)));
        return message;
    }

    private static String teleportCommand(ICommandSender sender, int x, String y, int z) {
        String target = sender instanceof EntityPlayer ? sender.getCommandSenderName() : "@p";
        return "/tp " + target + " " + x + " " + y + " " + z;
    }

    private static boolean isChinese(ICommandSender sender) {
        if (!(sender instanceof EntityPlayerMP)) {
            return false;
        }
        String lang = ((EntityPlayerMPAccessor) sender).retrolocater$getTranslator();
        return lang != null && lang.toLowerCase(Locale.ROOT).startsWith("zh");
    }

    @SuppressWarnings("unchecked")
    private static List<String> mobIds() {
        List<String> ids = new ArrayList<>();
        for (Object key : EntityList.stringToClassMapping.keySet()) {
            if (key instanceof String) {
                ids.add((String) key);
            }
        }
        Collections.sort(ids);
        return ids;
    }

    @Override
    public List addTabCompletionOptions(ICommandSender sender, String[] args) {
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
            return matching(args[2], PoiTracker.knownLootCategories());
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
