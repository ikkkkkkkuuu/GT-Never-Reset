package com.xyp.gtneverreset.common.command;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.util.ChatComponentTranslation;

import com.xyp.gtneverreset.common.me.routing.RecipeRoutingTasks;

public final class CommandPatternRouting extends CommandBase {

    @Override
    public String getCommandName() {
        return "gtnrpatternrouter";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/gtnrpatternrouter bench [runs]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] arguments) {
        if (arguments.length == 0 || arguments.length > 2 || !"bench".equals(arguments[0]))
            throw new WrongUsageException(getCommandUsage(sender));
        int runs = arguments.length == 2 ? parseIntBounded(sender, arguments[1], 1, 500) : 50;
        if (!RecipeRoutingTasks.benchmark(getCommandSenderAsPlayer(sender), runs)) {
            // #tr gtnr.command.pattern_routing.no_lookup
            // # Open the routing panel with an encoded pattern before benchmarking.
            // # zh_CN 请先用已编码样板打开路由侧栏，再运行性能测试。
            sender.addChatMessage(new ChatComponentTranslation("gtnr.command.pattern_routing.no_lookup"));
        }
    }
}
