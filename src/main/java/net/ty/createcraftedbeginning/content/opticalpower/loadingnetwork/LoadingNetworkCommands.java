package net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.ClickEvent.Action;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.ChunkStabilizerLocation;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.management.ChunkStabilizerMapTarget;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.management.ChunkStabilizerMembers;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.management.ChunkStabilizerSnapshot;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.management.ChunkStabilizerSnapshot.Member;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkRuntime.Status;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkSavedData.Summary;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID)
final class LoadingNetworkCommands {
    private static final int PAGE_SIZE = 8;
    private static final String PREFIX = "/ccb stabilizer ";
    private static final Pattern RGB = Pattern.compile("[0-9a-fA-F]{6}");
    private final CommandSourceStack source;
    private final ServerLevel level;
    private final LoadingNetworkSavedData data;
    private final UUID network;

    private LoadingNetworkCommands(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        source = context.getSource();
        level = source.getLevel();
        data = LoadingNetworkSavedData.get(level);
        network = UuidArgument.getUuid(context, "network");
        if (data.binding(network) == null) {
            throw error("unknown_network", network.toString());
        }
    }

    @SubscribeEvent
    private static void register(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("stabilizer").requires(source -> source.hasPermission(Commands.LEVEL_ADMINS));
        root.then(Commands.literal("list").executes(asCommand(context -> list(context.getSource(), 1))).then(Commands.argument("page", IntegerArgumentType.integer(1)).executes(asCommand(context -> list(context.getSource(), IntegerArgumentType.getInteger(context, "page"))))));
        root.then(Commands.literal("show").then(networkArgument().executes(asCommand(context -> new LoadingNetworkCommands(context).show(1))).then(Commands.argument("page", IntegerArgumentType.integer(1)).executes(asCommand(context -> new LoadingNetworkCommands(context).show(IntegerArgumentType.getInteger(context, "page")))))));
        root.then(Commands.literal("info").then(networkArgument().then(Commands.argument("member", UuidArgument.uuid()).executes(asCommand(context -> new LoadingNetworkCommands(context).info(UuidArgument.getUuid(context, "member")))))));
        for (Setting setting : Setting.values()) {
            RequiredArgumentBuilder<CommandSourceStack, UUID> member = Commands.argument("member", UuidArgument.uuid());
            member.then(Commands.literal("on").executes(asCommand(context -> new LoadingNetworkCommands(context).setMember(UuidArgument.getUuid(context, "member"), setting, true))));
            member.then(Commands.literal("off").executes(asCommand(context -> new LoadingNetworkCommands(context).setMember(UuidArgument.getUuid(context, "member"), setting, false))));
            root.then(Commands.literal(setting.key).then(networkArgument().then(member)));
        }
        root.then(Commands.literal("rename").then(networkArgument().then(Commands.argument("name", StringArgumentType.greedyString()).executes(asCommand(context -> new LoadingNetworkCommands(context).rename(StringArgumentType.getString(context, "name")))))));
        root.then(Commands.literal("color").then(networkArgument().then(Commands.literal("default").executes(asCommand(context -> new LoadingNetworkCommands(context).color("default")))).then(Commands.argument("rgb", StringArgumentType.word()).executes(asCommand(context -> new LoadingNetworkCommands(context).color(StringArgumentType.getString(context, "rgb")))))));
        event.getDispatcher().register(Commands.literal("ccb").then(root));
    }

    private static Command<CommandSourceStack> asCommand(CommandAction action) {
        return context -> {
            action.run(context);
            return Command.SINGLE_SUCCESS;
        };
    }

    private static RequiredArgumentBuilder<CommandSourceStack, UUID> networkArgument() {
        return Commands.argument("network", UuidArgument.uuid());
    }

    private static void list(CommandSourceStack source, int page) throws CommandSyntaxException {
        List<Summary> networks = LoadingNetworkSavedData.get(source.getLevel()).directory();
        int total = networks.size();
        int pages = pages(total, page);
        source.sendSuccess(() -> message("list", total, page, pages), false);
        for (Summary network : page(networks, page)) {
            String id = network.id().toString();
            source.sendSuccess(() -> suggest(message("network", network.name(), id, network.owner().toString(), network.members()), "show " + id), false);
        }
    }

    private static int pages(int size, int page) throws CommandSyntaxException {
        int pages = Math.max(1, Math.ceilDiv(size, PAGE_SIZE));
        if (page > pages) {
            throw error("invalid_page", page, pages);
        }

        return pages;
    }

    private static <T> List<T> page(List<T> entries, int page) {
        int start = (page - 1) * PAGE_SIZE;
        return entries.subList(start, start + Math.min(PAGE_SIZE, entries.size() - start));
    }

    private static MutableComponent message(String key, Object... arguments) {
        return CCBLang.translateDirect("command.stabilizer." + key, arguments);
    }

    private static CommandSyntaxException error(String key, Object... arguments) {
        return new SimpleCommandExceptionType(message(key, arguments)).create();
    }

    private static MutableComponent suggest(MutableComponent text, String command) {
        return text.withStyle(style -> style.withColor(ChatFormatting.AQUA).withClickEvent(new ClickEvent(Action.SUGGEST_COMMAND, PREFIX + command)));
    }

    private static Component state(boolean enabled) {
        String key = enabled ? "on" : "off";
        return message(key);
    }

    private static MutableComponent memberLine(Member member) {
        Status status = member.status();
        String host;
        if (member.train()) {
            host = "train";
        }
        else if (member.moving()) {
            host = "moving";
        }
        else if (member.physical()) {
            host = "physical";
        }
        else if (status == Status.ASSEMBLED) {
            host = "assembled";
        }
        else {
            host = "fixed";
        }
        String name = member.name();
        Component label = name.isBlank() ? CCBLang.translateDirect("loading_network.default_loader_name") : Component.literal(name);
        return message("member", label, message("host." + host), state(member.enabled()), message("status." + status.name().toLowerCase(Locale.ROOT)), member.identity().toString());
    }

    private static String hex(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }

    private void show(int page) throws CommandSyntaxException {
        ChunkStabilizerSnapshot snapshot = ChunkStabilizerMembers.create(data, network, false);
        List<Member> members = snapshot.members();
        int total = members.size();
        int pages = pages(total, page);
        String color = hex(snapshot.color());
        source.sendSuccess(() -> message("show", snapshot.name(), network.toString(), color, total, page, pages), false);
        for (Member member : page(members, page)) {
            source.sendSuccess(() -> suggest(memberLine(member), "info " + network + ' ' + member.identity()), false);
        }
    }

    private Member member(UUID identity) throws CommandSyntaxException {
        Member member = ChunkStabilizerMembers.find(level, network, identity);
        if (member == null) {
            throw error("unknown_member", identity.toString(), network.toString());
        }

        return member;
    }

    private void info(UUID identity) throws CommandSyntaxException {
        Member member = member(identity);
        source.sendSuccess(() -> memberLine(member), false);
        ChunkStabilizerLocation location = ChunkStabilizerMapTarget.resolve(source.getServer(), member);
        Component position;
        if (location == null) {
            position = message("position_unknown");
        }
        else {
            GlobalPos world = location.blockPosition();
            position = message("position", world.dimension().location().toString(), world.pos().toShortString());
        }
        source.sendSuccess(() -> position, false);
        source.sendSuccess(() -> message("beam", state(member.beamEnabled())), false);
        if (member.status() == Status.ASSEMBLED) {
            return;
        }

        String target = network.toString() + ' ' + identity + ' ';
        source.sendSuccess(() -> suggest(message("action.loading"), "loading " + target + (member.enabled() ? "off" : "on")).append("  ").append(suggest(message("action.beam"), "beam " + target + (member.beamEnabled() ? "off" : "on"))), false);
    }

    private void setMember(UUID identity, Setting setting, boolean enabled) throws CommandSyntaxException {
        Member member = member(identity);
        if (member.status() == Status.ASSEMBLED) {
            throw error("unsupported", identity.toString());
        }

        MinecraftServer server = source.getServer();
        if (setting == Setting.LOADING) {
            if (!data.runtime().control(server, network, identity, enabled)) {
                throw error("unknown_member", identity.toString(), network.toString());
            }
        }
        else {
            if (!data.setBeamEnabled(network, identity, enabled)) {
                throw error("unknown_member", identity.toString(), network.toString());
            }

            ChunkStabilizerMembers.updateLoadedBeam(server, data, member, enabled);
        }
        source.sendSuccess(() -> message("changed." + setting.key, identity.toString(), state(enabled)), true);
    }

    private void rename(String name) throws CommandSyntaxException {
        if (!data.rename(network, name)) {
            throw error("invalid_name", LoadingNetworkBinding.MAX_NAME_LENGTH);
        }

        source.sendSuccess(() -> message("renamed", network.toString(), name.strip()), true);
    }

    private void color(String value) throws CommandSyntaxException {
        Integer rgb = null;
        if (!"default".equals(value)) {
            if (!RGB.matcher(value).matches()) {
                throw error("invalid_color");
            }

            rgb = Integer.parseInt(value, 16);
        }
        if (!data.setColor(network, rgb)) {
            throw error("unknown_network", network.toString());
        }

        String color = hex(data.color(network));
        String key = rgb == null ? "color_reset" : "colored";
        source.sendSuccess(() -> message(key, network.toString(), color), true);
    }

    @FunctionalInterface
    private interface CommandAction {
        void run(CommandContext<CommandSourceStack> context) throws CommandSyntaxException;
    }

    private enum Setting {
        LOADING("loading"),
        BEAM("beam");

        private final String key;

        Setting(String key) {
            this.key = key;
        }
    }
}
