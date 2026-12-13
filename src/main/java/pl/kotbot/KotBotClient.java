package pl.kotbot;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public class KotBotClient implements ClientModInitializer {
    private static KeyBinding menuKey;
    private static boolean running = false;
    private static BlockPos target = null;
    private static int scanCooldown = 0;
    private static int actionCooldown = 0;

    @Override
    public void onInitializeClient() {
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.kotbot.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K,
                KeyBinding.Category.MISC
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new KotBotScreen());
            }
            tickBot(client);
        });
    }

    private static void tickBot(MinecraftClient client) {
        if (!running || client.player == null || client.world == null ||
                client.interactionManager == null || client.currentScreen != null) return;

        if (scanCooldown-- <= 0 || target == null || !isLog(client, target)) {
            target = findNearestLog(client);
            scanCooldown = 20;
        }
        if (target == null) {
            client.options.forwardKey.setPressed(false);
            return;
        }

        Vec3d playerPos = client.player.getPos();
        Vec3d blockCenter = Vec3d.ofCenter(target);
        double distance = playerPos.distanceTo(blockCenter);

        if (distance > 4.2) {
            client.options.forwardKey.setPressed(true);
            client.options.sprintKey.setPressed(false);
            client.player.getLookControl(); // no-op placeholder; rotation is handled below
            double dx = blockCenter.x - playerPos.x;
            double dz = blockCenter.z - playerPos.z;
            float yaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            client.player.setYaw(yaw);
            client.player.setHeadYaw(yaw);
        } else {
            client.options.forwardKey.setPressed(false);
            double dx = blockCenter.x - playerPos.x;
            double dz = blockCenter.z - playerPos.z;
            float yaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            client.player.setYaw(yaw);
            client.player.setHeadYaw(yaw);

            if (actionCooldown-- <= 0) {
                client.interactionManager.attackBlock(target, net.minecraft.util.math.Direction.UP);
                client.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
                actionCooldown = 8;
            }
            if (!isLog(client, target)) {
                target = null;
                scanCooldown = 0;
            }
        }
    }

    private static BlockPos findNearestLog(MinecraftClient client) {
        BlockPos origin = client.player.getBlockPos();
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.iterateOutwards(origin, 6, 4, 6)) {
            if (isLog(client, pos)) {
                double d = origin.getSquaredDistance(pos);
                if (d < bestDistance) {
                    bestDistance = d;
                    best = pos.toImmutable();
                }
            }
        }
        return best;
    }

    private static boolean isLog(MinecraftClient client, BlockPos pos) {
        if (client.world == null || pos == null) return false;
        BlockState state = client.world.getBlockState(pos);
        return state.isIn(BlockTags.LOGS);
    }

    public static void start() {
        running = true;
        target = null;
        scanCooldown = 0;
    }

    public static void stop(MinecraftClient client) {
        running = false;
        target = null;
        if (client != null) {
            client.options.forwardKey.setPressed(false);
            client.options.sprintKey.setPressed(false);
        }
    }

    public static boolean isRunning() {
        return running;
    }

    private static class KotBotScreen extends Screen {
        protected KotBotScreen() {
            super(Text.literal("KotBot"));
        }

        @Override
        protected void init() {
            int center = this.width / 2;
            int y = this.height / 2 - 30;

            this.addDrawableChild(ButtonWidget.builder(Text.literal("Scinanie drewna"), button -> {
                button.setMessage(Text.literal("Zadanie: scinanie drewna"));
            }).dimensions(center - 100, y - 35, 200, 20).build());

            this.addDrawableChild(ButtonWidget.builder(
                    Text.literal(running ? "STOP" : "START"),
                    button -> {
                        if (running) stop(MinecraftClient.getInstance());
                        else start();
                        button.setMessage(Text.literal(running ? "STOP" : "START"));
                    }).dimensions(center - 100, y, 95, 20).build());

            this.addDrawableChild(ButtonWidget.builder(Text.literal("Zamknij"), button -> {
                this.close();
            }).dimensions(center + 5, y, 95, 20).build());
        }

        @Override
        public void render(net.minecraft.client.gui.DrawContext context, int mouseX, int mouseY, float delta) {
            this.renderBackground(context, mouseX, mouseY, delta);
            context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, this.height / 2 - 65, 0xFFFFFF);
            context.drawCenteredTextWithShadow(this.textRenderer,
                    Text.literal(running ? "Status: dziala" : "Status: zatrzymany"),
                    this.width / 2, this.height / 2 + 5, 0xFFFFFF);
            super.render(context, mouseX, mouseY, delta);
        }
    }
}
