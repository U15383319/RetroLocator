package com.cosmos.retrolocater.command;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.PredictionStatus;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.api.SearchMode;
import com.cosmos.retrolocater.locate.BiomeLocator;
import com.cosmos.retrolocater.locate.StructureLocateHandler;
import com.cosmos.retrolocater.locate.StructureQuery;
import com.cosmos.retrolocater.mixin.EntityPlayerMPAccessor;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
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

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * /locate like in later versions, keeping the 1.12 form:
 * <pre>
 * /locate &lt;structure&gt;
 * /locate structure &lt;structure&gt; [predict|default|confirm]
 * /locate biome &lt;biome&gt;
 * </pre>
 * Replaces CommandLocate's behaviour through MixinCommandLocate, so the command keeps its name, permission level
 * and place in /help. Messages reuse vanilla's translation keys, so clients without this mod still see them in
 * their own language.
 */
public final class LocateCommand {

    public static final String USAGE = "/locate <structure> | /locate structure <structure> [predict|default|confirm] | /locate biome <biome>";

    private static final String STRUCTURE = "structure";
    private static final String BIOME = "biome";
    private static final List<String> VANILLA_STRUCTURES = Arrays.asList("Stronghold", "Monument", "Village", "Mansion", "EndCity", "Fortress", "Temple", "Mineshaft");

    private LocateCommand() {
    }

    public static void execute(ICommandSender sender, String[] args) throws CommandException {
        String mode = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        if ((args.length == 2 || args.length == 3) && STRUCTURE.equals(mode)) {
            locateStructure(sender, args[1], args.length == 3 ? searchMode(args[2]) : SearchMode.DEFAULT);
        } else if (args.length == 2 && BIOME.equals(mode)) {
            locateBiome(sender, args[1]);
        } else if (args.length == 1 && !STRUCTURE.equals(mode) && !BIOME.equals(mode)) {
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
            // Vanilla's lookup, which Retro Locater extends with modded structures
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
        // Predictions may be settled by generating their chunks first (compat.confirmMode)
        boolean later = RetroLocaterAPI.locateStructureConfirmed(server, name, sender.getPosition(), sender, sender, requested,
                (pos, status, ruledOut) -> report(sender, server, name, pos, status, ruledOut));
        if (later) {
            ITextComponent wait = new TextComponentString(isChinese(sender) ? "正在生成预测位置附近的区块来确认，请稍候……"
                    : "Generating the area around the predicted position to see whether it is really there...");
            wait.getStyle().setColor(TextFormatting.GRAY);
            sender.sendMessage(wait);
        }
    }

    private static void report(ICommandSender sender, WorldServer world, String name, @Nullable BlockPos pos, PredictionStatus status, int ruledOut) {
        if (pos == null) {
            ITextComponent failure = new TextComponentTranslation("commands.locate.failure", name);
            failure.getStyle().setColor(TextFormatting.RED);
            sender.sendMessage(failure);
            return;
        }
        ITextComponent message = located(name, pos);
        if (status == PredictionStatus.UNCONFIRMED) {
            // Plain text in the player's language: clients without this mod have no translations for it
            boolean chinese = isChinese(sender);
            PredictionReliability reliability = RetroLocaterAPI.predictionReliability(world, name, pos);
            String tier = reliability == null ? "" : (chinese ? "；" : "; ") + ReliabilityText.describe(reliability, chinese);
            // Confirming gave up: say so, or it reads like any prediction
            String gaveUp = ruledOut == 0 ? "" : chinese ? "生成确认了 " + ruledOut + " 处预测位置都没有，这是下一个"
                    : "none of the " + ruledOut + " predicted spots checked by generating them had it, this is the next one, ";
            ITextComponent note = new TextComponentString(chinese ? "（" + gaveUp + "预测位置，那里还没生成，可能不存在" + tier + "）"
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
        if (!(world instanceof WorldServer)) {
            throw new CommandException("This command only works on the server");
        }
        List<Biome> biomes = BiomeLocator.matchingBiomes(StructureQuery.parse(name));
        if (biomes.isEmpty()) {
            throw new CommandException("Unknown biome: " + name);
        }
        int radius = RetroLocaterConfig.biomes.searchRadius;
        BlockPos pos = BiomeLocator.locate((WorldServer) world, biomes, sender.getPosition(), radius);
        if (pos == null) {
            throw new CommandException("Could not find " + name + " within " + radius + " blocks");
        }
        sender.sendMessage(located(name, pos));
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
            List<String> options = new ArrayList<>(Arrays.asList(STRUCTURE, BIOME));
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
