package com.minecopilot.companion;

import com.minecopilot.MineCopilot;
import com.minecopilot.ServerLifecycle;
import com.minecopilot.config.GeneralConfig.Access;
import com.minecopilot.tools.*;
import com.minecopilot.tools.builtin.*;
import com.minecopilot.util.Json;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.*;

import java.util.*;

@GameTestHolder("minecopilot")
@PrefixGameTestTemplate(false)
public class ArcanaTest {
    @GameTest(template="audit")
    public static void arcana(GameTestHelper h) {
        var level = h.getLevel();
        var player = new FakePlayer(level,new GameProfile(UUID.randomUUID(),"arcana"));
        var start = h.absolutePos(new BlockPos(4,1,4));
        for (int dx=-3;dx<=5;dx++) for(int dz=-3;dz<=4;dz++) {
            var pos=start.offset(dx,0,dz);
            level.setBlockAndUpdate(pos.below(), Blocks.GRASS_BLOCK.defaultBlockState());
            for(int y=0;y<5;y++) level.setBlockAndUpdate(pos.above(y),Blocks.AIR.defaultBlockState());
        }
        player.setPos(start.getBottomCenter());
        MineIOCompanion.control(player.createCommandSourceStack(),player,"chamar");
        var bot = MineIOCompanion.find(player);
        h.assertTrue(bot!=null,"missing companion");
        bot.waitHere();
        bot.setPos(start.east(2).getBottomCenter());
        bot.setOnGround(true);
        var context = new ToolContext(player,null,null,"pega madeira");
        var entry = CompanionData.get(level.getServer()).entry(player.getUUID());
        player.getInventory().add(new ItemStack(Items.DIAMOND,3));
        entry.inventory.addItem(new ItemStack(Items.APPLE,2));
        var human = Json.parseObject(new PlayerStatusTool().execute(context,Map.of()).dataJson());
        var mino = Json.parseObject(new CompanionStatusTool().execute(context,Map.of()).dataJson());
        boolean modded = Boolean.parseBoolean(System.getenv("MINO_WANDROUS"));
        h.assertTrue(human.has("inventario")==modded && mino.has("mochila")==modded,"privacy");
        if (modded) {
            h.assertTrue(mino.getAsJsonObject("recursos").get("minecraft:apple").getAsInt()==2
                    && !mino.toString().contains("minecraft:diamond"),"robot inventory");
            h.assertTrue(human.toString().contains("minecraft:diamond") && !human.toString().contains("minecraft:apple"),"player inventory");
            var tool = new RecipeLookupTool();
            var output = tool.execute(context,Map.of("item","wandrous:accelerate_cast"));
            var recipe = output.dataJson();
            h.assertTrue(output.isOk() && recipe.contains("wandrous:arcane_inscribing")
                    && recipe.contains("wandrous:power") && recipe.contains("minecraft:sugar")
                    && recipe.contains("tier"),"inscribing details " + recipe);
            var uses = tool.execute(context,Map.of("item","minecraft:sugar","modo","ingrediente"));
            h.assertTrue(uses.dataJson().contains("wandrous:accelerate"),"inscribing ingredient");
            MineCopilot.LOGGER.info("F8 PASS wandrous lookup, glyphs, ingredient and separate visible inventories");
        } else {
            h.assertTrue(!mino.has("recursos") && mino.has("mochila_oculta") && human.has("inventario_oculto"),"hidden inventories");
            Access.COMPANION.update(true);
            var robotOnly = new CompanionStatusTool().execute(context,Map.of()).dataJson();
            h.assertTrue(robotOnly.contains("minecraft:apple") && !Access.PLAYER.enabled(),"independent access");
            Access.COMPANION.update(false);
            Access.MINING.update(false);
            try {
                new AgentTaskTool().validate(Map.of("acao","minerar","bloco","minecraft:oak_log","x",1,"y",2,"z",3));
                h.fail("mining was disabled");
            } catch (ToolValidationException expected) {
                h.assertTrue(expected.getMessage().contains("allowMining=false"),"explicit reason");
            } finally {
                Access.MINING.update(true);
            }
            var command = level.getServer().getCommands().getDispatcher().getRoot().getChild("mineio").getChild("acesso");
            h.assertTrue(!command.canUse(player.createCommandSourceStack()),"no remote config write");
            MineCopilot.LOGGER.info("F8 PASS privacy, disabled mining and remote settings denied");
        }
        var trunk = start.east(3);
        var post = start.south(3);
        for(int i=0;i<3;i++) {
            level.setBlockAndUpdate(trunk.above(i),Blocks.OAK_LOG.defaultBlockState());
            level.setBlockAndUpdate(post.above(i),Blocks.OAK_LOG.defaultBlockState());
        }
        level.setBlockAndUpdate(trunk.above(3),Blocks.OAK_LEAVES.defaultBlockState());
        var scan = new ScanSurroundingsTool().execute(context,Map.of("raio",4,"bloco","#minecraft:logs"));
        var found = Json.parseObject(scan.dataJson()).getAsJsonArray("blocos_encontrados");
        h.assertTrue(found.size()==1,"filter bare post");
        var first = found.get(0).getAsJsonObject();
        h.assertTrue(first.get("bloco").getAsString().equals("minecraft:oak_log")
                && first.get("x").getAsInt()==trunk.getX() && first.get("y").getAsInt()==trunk.getY()
                && first.get("z").getAsInt()==trunk.getZ(),"real target");
        entry.inventory.addItem(new ItemStack(Items.IRON_AXE));
        var manager = ServerLifecycle.get(level.getServer()).tasks();
        var result = manager.start(context,Map.of("acao","minerar","bloco","minecraft:oak_log",
                "x",trunk.getX(),"y",trunk.getY(),"z",trunk.getZ()));
        for(int tick=0;tick<30 && !result.isDone();tick++) {
            for(var drop:entry.task.pendingDrops) {
                if (level.getEntity(drop.id()) instanceof net.minecraft.world.entity.item.ItemEntity item) item.setNoPickUpDelay();
            }
            manager.tick();
        }
        h.assertTrue(result.isDone() && result.join().isOk() && level.isEmptyBlock(trunk)
                && entry.inventory.countItem(Items.OAK_LOG)==1 && player.getInventory().countItem(Items.OAK_LOG)==0,
                "wood transfer " + entry.task.result().message());
        MineCopilot.LOGGER.info("F8 PASS tree scan and wood transfer");
        h.succeed();
    }
}
