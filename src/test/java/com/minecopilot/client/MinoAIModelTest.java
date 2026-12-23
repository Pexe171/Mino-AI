package com.minecopilot.client;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MinoAIModelTest {
    @Test
    void bakedModelHasAllCubesAndMovesOppositeLimbs() {
        var root = MinoAIModel.createBodyLayer().bakeRoot();
        var model = new MinoAIModel<>(root);
        int[] cubeCount = {0};
        root.visit(new com.mojang.blaze3d.vertex.PoseStack(),
                (pose, path, index, cube) -> cubeCount[0]++);
        assertEquals(21, cubeCount[0]);
        model.setupAnim(null, 0, 1, 0, 45, 10);
        var body = root.getChild("body");
        assertEquals(Math.PI / 4, body.getChild("head").yRot, 0.0001);
        assertTrue(root.getChild("left_leg").xRot > 0);
        assertTrue(body.getChild("left_arm").xRot < 0);
        model.setupAnim(null, 0, 0, 0, 0, 0);
        assertEquals(0F, root.getChild("left_leg").xRot, 0.0001F);
        assertEquals(0F, body.getChild("left_arm").xRot, 0.0001F);
    }

    @Test
    void originalTextureMatchesModelDimensions() throws IOException {
        try (var input = getClass().getResourceAsStream("/assets/minecopilot/textures/entity/mino_ai.png")) {
            assertNotNull(input);
            var image = ImageIO.read(input);
            assertNotNull(image);
            assertEquals(64, image.getWidth());
            assertEquals(64, image.getHeight());
        }
    }
}
