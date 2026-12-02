package com.xyp.gtnrlib.command.tree;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

import net.minecraft.command.ICommand;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

import com.google.common.collect.Maps;
import com.xyp.gtnrlib.command.brigadier.CommandDispatcher;
import com.xyp.gtnrlib.command.brigadier.arguments.StringArgumentType;
import com.xyp.gtnrlib.command.brigadier.builder.LiteralArgumentBuilder;
import com.xyp.gtnrlib.command.brigadier.builder.RequiredArgumentBuilder;
import com.xyp.gtnrlib.command.brigadier.tree.CommandNode;
import com.xyp.gtnrlib.command.brigadier.tree.LiteralCommandNode;
import com.xyp.gtnrlib.command.brigadier.tree.RootCommandNode;
import com.xyp.gtnrlib.command.tree.serialization.ArgumentTypes;
import com.xyp.gtnrlib.network.GTNRLibNetwork;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;

/** Sends each player the commands they are permitted to use. */
public final class CommandTreeService {

    private CommandTreeService() {}

    public static void init() {
        ArgumentTypes.init();
        CommandTreeDefinitions.init();
        FMLCommonHandler.instance()
            .bus()
            .register(new CommandTreeService());
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.player instanceof EntityPlayerMP) {
            EntityPlayerMP player = (EntityPlayerMP) event.player;
            sendCommands(player);
        }
    }

    @SuppressWarnings("unchecked")
    private void sendCommands(EntityPlayerMP player) {
        Map<String, ICommand> commands = (Map<String, ICommand>) MinecraftServer.getServer()
            .getCommandManager()
            .getCommands();
        GTNRLibNetwork.sendCommands(CommandTreeCodec.create(createTree(commands, player)), player);
    }

    static RootCommandNode<ISuggestionProvider> createTree(Map<String, ICommand> commandMap, ICommandSender sender) {
        CommandDispatcher<CommandSource> dispatcher = new CommandDispatcher<>();

        Map<ICommand, LiteralCommandNode<CommandSource>> nodes = new IdentityHashMap<>();
        Set<ICommand> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (var entry : commandMap.entrySet()) {
            ICommand command = entry.getValue();
            if (!seen.add(command) || !command.canCommandSenderUseCommand(sender)) continue;
            String primary = command.getCommandName();
            String name = commandMap.get(primary) == command ? primary : entry.getKey();
            var node = commandNode(command, name);
            dispatcher.getRoot()
                .addChild(node);
            nodes.put(command, node);
        }
        for (var entry : commandMap.entrySet()) {
            var target = nodes.get(entry.getValue());
            if (target != null && !entry.getKey()
                .equals(target.getName())) {
                dispatcher.register(
                    LiteralArgumentBuilder.<CommandSource>literal(entry.getKey())
                        .redirect(target));
            }
        }

        // Convert to client-side tree and send
        CommandSource source = CommandSource.adapt(sender);
        Map<CommandNode<CommandSource>, CommandNode<ISuggestionProvider>> nodeMapping = Maps.newHashMap();
        RootCommandNode<ISuggestionProvider> clientRoot = new RootCommandNode<ISuggestionProvider>();
        nodeMapping.put(dispatcher.getRoot(), clientRoot);
        new CommandTreeConverter(nodeMapping, source).convertChildren(dispatcher.getRoot(), clientRoot);

        return clientRoot;
    }

    private static LiteralCommandNode<CommandSource> commandNode(ICommand command, String name) {
        var definition = CommandTreeDefinitions.getCompatCommand(command.getClass());
        if (definition == null) {
            return LiteralArgumentBuilder.<CommandSource>literal(name)
                .then(
                    RequiredArgumentBuilder.<CommandSource, String>argument("params", StringArgumentType.greedyString())
                        .suggests((context, suggestions) -> suggestions.buildFuture()))
                .build();
        }
        if (definition.getName()
            .equals(name)) return definition;
        var renamed = LiteralArgumentBuilder.<CommandSource>literal(name)
            .requires(definition.getRequirement())
            .executes(definition.getCommand());
        for (var child : definition.getChildren()) renamed.then(child);
        return renamed.build();
    }
}
