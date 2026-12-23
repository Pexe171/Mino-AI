package com.minecopilot.companion;

import com.minecopilot.MineCopilot;
import com.minecopilot.ServerLifecycle;
import com.minecopilot.tools.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.neoforge.gametest.*;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import com.minecopilot.ai.AssistantEngine;
import com.minecopilot.provider.*;
import com.minecopilot.security.PermissionLevel;
import com.minecopilot.util.Json;

@GameTestHolder("minecopilot")
@PrefixGameTestTemplate(false)
public class Phase8Test {
    private static void check(GameTestHelper h, boolean condition, String name) {
        h.assertTrue(condition, name);
        MineCopilot.LOGGER.info("F8 PASS {}", name);
    }

    private static final class Script implements AiProvider {
        final List<ChatRequest> requests = new ArrayList<>();
        final List<ToolCallSpec> calls = new ArrayList<>();
        boolean repeat;
        public String id() { return "test"; }
        public String displayName() { return "test"; }
        public CompletableFuture<ProviderHealth> checkHealth() { throw new UnsupportedOperationException(); }
        public CompletableFuture<ChatResponse> chat(ChatRequest request) {
            requests.add(request);
            return CompletableFuture.completedFuture(new ChatResponse("ok",
                    repeat || requests.size()==1 ? List.copyOf(calls) : List.of(), TokenUsage.EMPTY,"","test"));
        }
        AssistantEngine engine(ToolExecutor executor) {
            return new AssistantEngine(this,new ProviderSettings("test","","","test",0,128,5,true),
                    null,null,null,null,executor,Runnable::run);
        }
    }

    @GameTest(template="audit", timeoutTicks=600)
    public static void physical(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        var player = h.makeMockServerPlayerInLevel();
        var pos = h.absolutePos(new BlockPos(3,1,3));
        for (int x=1;x<11;x++) for(int z=1;z<=11;z++) {
            var feet = h.absolutePos(new BlockPos(x,1,z));
            level.setBlockAndUpdate(feet.below(),Blocks.STONE.defaultBlockState());
            for (int dy=0;dy<3;dy++) level.setBlockAndUpdate(feet.above(dy),Blocks.AIR.defaultBlockState());
        }
        player.setPos(pos.getBottomCenter());
        var service = ServerLifecycle.get(server);
        var manager = service.tasks();
        var context = new ToolContext(player,null,null,"minerar pedras e voltar");
        MineIOCompanion.control(player.createCommandSourceStack(), player,"chamar");
        var bot = MineIOCompanion.find(player);
        check(h,bot != null,"spawn");
        bot.waitHere();
        bot.setPos(pos.east(2).getBottomCenter());
        var data = CompanionData.get(server);
        var entry = data.entry(player.getUUID());
        var inv = entry.inventory;
        check(h, inv.addItem(new ItemStack(Items.APPLE,65)).isEmpty() && inv.countItem(Items.APPLE)==65,"stack limits");
        inv.removeItem(0,64);
        check(h, inv.countItem(Items.APPLE)==1,"extract");
        inv.clearContent();
        var target = pos.east(3).south(1);
        for (int i=0;i<8;i++) {
            level.setBlockAndUpdate(target.south(i).below(), Blocks.DEEPSLATE.defaultBlockState());
            level.setBlockAndUpdate(target.south(i), Blocks.STONE.defaultBlockState());
        }
        var mine = Map.<String,Object>of("acao","minerar","x",target.getX(),"y",target.getY(),
                "z",target.getZ(),"bloco","minecraft:stone","max_blocos",8);
        var unsafe = new HashMap<>(mine);
        unsafe.put("x",pos.getX());
        unsafe.put("y",pos.getY()-1);
        unsafe.put("z",pos.getZ());
        check(h,!manager.start(context,unsafe).join().isOk(),"owner support denied");
        unsafe.put("x",bot.getBlockX());
        check(h,!manager.start(context,unsafe).join().isOk(),"robot support denied");
        unsafe.put("y",pos.getY());
        check(h,!manager.start(context,unsafe).join().isOk(),"missing block");
        var far = Map.<String,Object>of("acao","caminhar","x",pos.getX()+500,"z",pos.getZ());
        check(h,!manager.start(context,far).join().isOk() && entry.task.state==CompanionTask.State.FAILED,"radius denied");
        var missing = manager.start(context,mine);
        manager.tick();
        check(h,missing.isDone() && !missing.join().isOk(),"missing tool");
        inv.setItem(0,new ItemStack(Items.IRON_PICKAXE));
        var queued = manager.start(context,mine);
        service.emergencyStop(player);
        check(h,queued.join().status()==ToolResult.Status.CANCELLED,"cancel before first tick");
        var cancelled = manager.start(context,mine);
        bot.setOnGround(true);
        manager.tick();
        var second = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        service.emergencyStop(second);
        check(h,!cancelled.isDone() && !inv.stillValid(second),"other owner denied");
        service.emergencyStop(player);
        check(h,cancelled.join().status()==ToolResult.Status.CANCELLED && level.getBlockState(target).is(Blocks.STONE),"stop");
        var drop = new ItemEntity(level,bot.getX(),bot.getY(),bot.getZ(),new ItemStack(Items.APPLE,2));
        level.addFreshEntity(drop);
        drop.setNeverPickUp();
        var gather = Map.<String,Object>of("acao","coletar","item","minecraft:apple","max_itens",1);
        var blocked = manager.start(context,gather);
        manager.tick();
        check(h,!blocked.join().isOk() && inv.countItem(Items.APPLE)==0,"blocked pickup");
        drop.setNoPickUpDelay();
        for (int i=0;i<27;i++) inv.setItem(i,new ItemStack(Items.DIRT,64));
        check(h,inv.addItem(new ItemStack(Items.APPLE,3)).getCount()==3 && inv.capacity(new ItemStack(Items.APPLE))==0,"full inventory");
        var full = manager.start(context,gather);
        manager.tick();
        check(h,full.isDone() && !full.join().isOk() && drop.getItem().getCount()==2,"full gather");
        var fullMine = manager.start(context,mine);
        manager.tick();
        check(h,fullMine.isDone() && !fullMine.join().isOk() && level.getBlockState(target).is(Blocks.STONE),"full mining");
        for (int i=0;i<27;i++) inv.removeItem(i,64);
        level.setBlockAndUpdate(target.above(),Blocks.LAVA.defaultBlockState());
        check(h,!manager.start(context,mine).join().isOk(),"lava");
        level.setBlockAndUpdate(target.above(),Blocks.AIR.defaultBlockState());
        var partial = manager.start(context,gather);
        manager.tick();
        check(h,partial.isDone() && partial.join().isOk() && inv.countItem(Items.APPLE)==1 && drop.getItem().getCount()==1,"partial pickup "+entry.task.result().message()+" inv="+inv.countItem(Items.APPLE)+" world="+drop.getItem());
        drop.discard();
        var gone = manager.start(context,gather);
        manager.tick();
        check(h,!gone.join().isOk() && inv.countItem(Items.APPLE)==1,"missing drop");
        var scarce = new ItemEntity(level,bot.getX(),bot.getY(),bot.getZ(),new ItemStack(Items.APPLE,2));
        level.addFreshEntity(scarce);
        var six = manager.start(context,Map.of("acao","coletar","item","minecraft:apple","max_itens",6));
        manager.tick();
        manager.tick();
        check(h,six.isDone() && !six.join().isOk() && entry.task.progress==2 && inv.countItem(Items.APPLE)==3
                && !scarce.isAlive(),"two of six no false success");
        var contested = new ItemEntity(level,pos.getX()+0.5,pos.getY(),pos.getZ()+0.5,new ItemStack(Items.APPLE));
        level.addFreshEntity(contested);
        var race = manager.start(context,gather);
        manager.tick();
        check(h,!race.isDone(),"approaching contested item");
        contested.playerTouch(second);
        manager.tick();
        check(h,race.isDone() && !race.join().isOk() && entry.task.progress==0 && inv.countItem(Items.APPLE)==3
                && second.getInventory().countItem(Items.APPLE)==1,"picked by other player");
        for (var face : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            level.setBlockAndUpdate(target.relative(face),Blocks.OBSIDIAN.defaultBlockState());
        }
        var inaccessible = manager.start(context,mine);
        manager.tick();
        check(h,inaccessible.isDone() && !inaccessible.join().isOk(),"sealed target");
        for (var face : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            level.setBlockAndUpdate(target.relative(face),Blocks.AIR.defaultBlockState());
        }
        level.setBlockAndUpdate(target.south(),Blocks.STONE.defaultBlockState());
        var leaving = manager.start(context,mine);
        service.onPlayerLeft(player);
        check(h,leaving.isDone() && !leaving.join().isOk() && entry.task.state==CompanionTask.State.PAUSED,"logout paused");
        level.setBlockAndUpdate(target,Blocks.AIR.defaultBlockState());
        var resume = manager.start(context,Map.of("acao","retomar","id",entry.task.id.toString()));
        manager.tick();
        check(h,resume.isDone() && !resume.join().isOk() && entry.task.progress==0
                && entry.task.state==CompanionTask.State.PAUSED,"resume revalidates target");
        service.emergencyStop(player);
        level.setBlockAndUpdate(target,Blocks.STONE.defaultBlockState());

        var protectedPos = new java.util.concurrent.atomic.AtomicReference<>(target);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) -> {
                    if (event.getPos().equals(protectedPos.get())) event.setCanceled(true);
                });
        var protectedMine = manager.start(context,mine);
        for (int i=0;i<20 && !protectedMine.isDone();i++) manager.tick();
        check(h,protectedMine.isDone() && !protectedMine.join().isOk()
                && level.getBlockState(target).is(Blocks.STONE) && entry.task.uncertain,"break event protection");
        protectedPos.set(null);
        var before = player.position();
        var executor = new ToolExecutor(service.tools(), Runnable::run,2);
        var defs = service.tools().definitions(PermissionLevel.WORLD_MODIFY);
        var history = List.of(ChatMessage.system("instructions"),ChatMessage.user("previous"),
                ChatMessage.assistant("history"),ChatMessage.user(context.objective()));
        var failure = new Script();
        failure.calls.add(new ToolCallSpec("bad","agent_task",Json.COMPACT.toJson(far)));
        failure.calls.add(new ToolCallSpec("skip","companion_status","{}"));
        failure.engine(executor).ask(history,defs,context,null).join();
        var after = failure.requests.getLast().messages();
        check(h,after.size()==7 && after.subList(0,4).equals(history) && after.get(4).role()==ChatRole.ASSISTANT
                && after.get(5).role()==ChatRole.TOOL && "bad".equals(after.get(5).toolCallId())
                && after.get(5).content().contains("FAILED") && after.get(6).content().contains("error"),"AI failure history and skip");
        var loop = new Script();
        loop.repeat = true;
        loop.calls.add(new ToolCallSpec("again","companion_status","{}"));
        var limit = loop.engine(executor).ask(history,defs,context,null).join();
        check(h,limit.text().contains("Limite") && limit.toolLog().size()==6
                && limit.toolLog().get(2).contains("repetida"),"AI bounded loop");
        var stopped = new ToolContext(player,null,null);
        stopped.cancelledFlag().set(true);
        var cancelAI = new Script();
        cancelAI.engine(executor).ask(history,defs,stopped,null).join();
        check(h,cancelAI.requests.isEmpty(),"AI cancel");
        var ai = new Script();
        ai.calls.add(new ToolCallSpec("mine","agent_task",Json.COMPACT.toJson(mine)));
        service.permissions().setConfirmationHandler(a -> a.onDenied().accept("test"));
        check(h,executor.execute("agent_task", Json.COMPACT.toJson(mine),context).join().status()==ToolResult.Status.DENIED,"deny mining");
        service.permissions().setConfirmationHandler(a -> a.onApproved().run());
        var result = ai.engine(executor).ask(history,defs,context,null);
        check(h,!result.isDone() && ai.requests.size()==1,"AI waits for execution");
        var miningTask = entry.task;
        var home = pos.east(2);
        var walk = result.thenCompose(ignored -> manager.start(context,Map.of(
                "acao","caminhar","x",home.getX(),"y",home.getY(),"z",home.getZ())));
        h.succeedWhen(() -> {
            h.assertTrue(walk.isDone(),"waiting on return "+entry.task.result());
            h.assertTrue(result.isDone(),"still mining " + entry.task.result());
            var outcome = result.join();
            var finalMessages = ai.requests.getLast().messages();
            check(h,ai.requests.size()==2 && finalMessages.subList(0,4).equals(history)
                    && finalMessages.getLast().content().contains("COMPLETED")
                    && finalMessages.getLast().content().contains("minecraft:cobblestone")
                    && finalMessages.getLast().content().contains("plano"),"AI receives verified task " + outcome.toolLog());
            check(h, inv.countItem(Items.COBBLESTONE)==8 && miningTask.progress==8,"eight real drops");
            check(h, player.position().distanceTo(before)<0.1 && player.getInventory().countItem(Items.COBBLESTONE)==0,"player untouched");
            check(h, inv.getItem(CompanionInventory.HAND).getDamageValue()==8,"tool wear");
            check(h,walk.join().isOk() && bot.blockPosition().equals(home),"walk home");
            for (int i=0;i<8;i++) h.assertTrue(level.isEmptyBlock(target.south(i)),"stone removed");
        });
    }

    @GameTest(template="audit")
    public static void persisted(GameTestHelper h) {
        var data = CompanionData.get(h.getLevel().getServer());
        var owner = UUID.fromString("d5e49a03-a69a-4455-a227-8c4f742c88bc");
        var entry = data.entry(owner);
        var level = h.getLevel();
        var service = ServerLifecycle.get(level.getServer());
        var player = new net.neoforged.neoforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(owner,"reboot"));
        var pos = h.absolutePos(new BlockPos(4,1,4));
        for (int dx=-2;dx<=2;dx++) for (int dz=-2;dz<=2;dz++) {
            var at = pos.offset(dx,0,dz);
            level.setBlockAndUpdate(at.below(),Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(at,Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(at.above(),Blocks.AIR.defaultBlockState());
        }
        player.setPos(pos.getBottomCenter());
        MineIOCompanion.control(player.createCommandSourceStack(),player,"chamar");
        var bot = MineIOCompanion.find(player);
        var ctx = new ToolContext(player,null,null,"recover apples");
        if (Boolean.parseBoolean(System.getenv("MINO_RESTART"))) {
            check(h,entry.inventory.countItem(Items.APPLE)==11,"reboot storage");
            check(h,entry.inventory.getItem(27).getDamageValue()==12,"reboot tool");
            check(h,entry.task != null && entry.task.progress==2 && entry.task.state==CompanionTask.State.PAUSED,"reboot pause");
            check(h,entry.task.goal.equals("recover apples") && entry.task.received.get("minecraft:apple")==2
                    && entry.task.companion.equals(bot.getUUID()),"reboot identity objective and receipts");
        } else {
            if (entry.task != null) service.emergencyStop(player);
            entry.inventory.clearContent();
            entry.inventory.setItem(0,new ItemStack(Items.APPLE,9));
            var tool = new ItemStack(Items.IRON_PICKAXE);
            tool.setDamageValue(12);
            entry.inventory.setItem(27,tool);
            var drop = new ItemEntity(level, bot.getX(),bot.getY(),bot.getZ(),new ItemStack(Items.APPLE,2));
            level.addFreshEntity(drop);
            var task = service.tasks().start(ctx,Map.of("acao","coletar","item","minecraft:apple","max_itens",6));
            service.tasks().tick();
            check(h,!task.isDone() && entry.task.progress==2 && !drop.isAlive(),"live partial before reboot");
            service.onPlayerLeft(player);
            check(h,entry.task.state==CompanionTask.State.PAUSED,"paused for shutdown");
            // Also exercise the recovery path for a save captured between ticks.
            entry.task.state = CompanionTask.State.EXECUTING;
            var crash = CompanionData.load(data.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess()),level.registryAccess());
            check(h,crash.entry(owner).task.state==CompanionTask.State.PAUSED
                    && crash.entry(owner).task.id.equals(entry.task.id),"in-flight snapshot pauses");
            entry.task.state = CompanionTask.State.PAUSED;
            data.setDirty();
            h.getLevel().getServer().overworld().getDataStorage().save();
            check(h,true,"saved restart fixture");
        }
        h.succeed();
    }
}
