package com.chigusa.jsnathletic.course;

import com.chigusa.jsnathletic.JsnAthletic;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * OP用：いちばん近いスタート（32ブロック以内）のコースの名前を変える・記録を消す。
 * /athletic rename <名前>  /athletic reset
 */
@EventBusSubscriber(modid = JsnAthletic.MODID)
public final class CourseCommands {
    private static final int RANGE = 32;

    /** いちばん近いスタートの床 */
    static StartBlockEntity nearest(ServerPlayer p) {
        BlockPos c = p.blockPosition();
        StartBlockEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos b : BlockPos.betweenClosed(c.offset(-RANGE, -8, -RANGE), c.offset(RANGE, 8, RANGE))) {
            if (p.level().getBlockEntity(b) instanceof StartBlockEntity s) {
                double d = b.distSqr(c);
                if (d < bestD) {
                    bestD = d;
                    best = s;
                }
            }
        }
        return best;
    }

    private static int msg(CommandSourceStack s, String t) {
        s.sendSuccess(() -> Component.literal(t), true);
        return 1;
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("athletic").requires(s -> s.hasPermission(2))
                .then(Commands.literal("rename").then(Commands.argument("name", StringArgumentType.greedyString()).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    StartBlockEntity s = nearest(p);
                    if (s == null) return msg(ctx.getSource(), "§c近く（" + RANGE + "ブロック以内）にスタートの床がないよ");
                    String old = RunService.courseName(p.serverLevel(), s.getBlockPos());
                    s.name = StringArgumentType.getString(ctx, "name");
                    s.setChanged();
                    return msg(ctx.getSource(), "コースの名前を「" + old + "」→「" + s.name + "」にしたよ（記録はそのまま。消すなら /athletic reset）");
                })))
                .then(Commands.literal("reset").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    StartBlockEntity s = nearest(p);
                    if (s == null) return msg(ctx.getSource(), "§c近く（" + RANGE + "ブロック以内）にスタートの床がないよ");
                    String key = p.level().dimension().location().toString() + "|" + s.getBlockPos().asLong();
                    RunService.Records rec = RunService.Records.get(p.server);
                    rec.courses.remove(key);
                    rec.setDirty();
                    return msg(ctx.getSource(), "「" + RunService.courseName(p.serverLevel(), s.getBlockPos()) + "」のランキングを消したよ");
                })));
    }

    private CourseCommands() {}
}
