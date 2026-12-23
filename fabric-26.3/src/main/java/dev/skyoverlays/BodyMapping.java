package dev.skyoverlays;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.UvMapping;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Tells the shader how far each point of a model is from the player's chest, so the sky lies over all parts as one
 * picture. The shader ignores the usual colors and overlay, so the distance travels in their place.
 */
public record BodyMapping(Vector3f chest, float unit, int settings) implements UvMapping {
    /** Marks our own draws. Outlines go through here too, and their color must stay. */
    private static final int MARK = 0x5A;

    /** The pose has to be the one all parts of the player start from. */
    static BodyMapping from(PoseStack pose, int settings) {
        Matrix4f matrix = pose.last().pose();
        // Half a block below the neck, and down is positive there.
        Vector3f chest = matrix.transformPosition(0.0F, 0.5F, 0.0F, new Vector3f());
        float size = matrix.transformDirection(0.0F, 1.0F, 0.0F, new Vector3f()).length();
        // Menus draw the player many units high. There the shader wants blocks.
        return new BodyMapping(chest, size > 4.0F ? size : 1.0F, settings);
    }

    /** The tint for the draw. Alpha is 0, which no outline has. */
    public int tint() {
        return settings << 8 | MARK;
    }

    @Override
    public float getU(float u) {
        return u;
    }

    @Override
    public float getV(float v) {
        return v;
    }

    @Override
    public VertexConsumer wrap(VertexConsumer buffer) {
        return new Writer(buffer, this, new Vector3f());
    }

    private record Writer(VertexConsumer out, BodyMapping body, Vector3f at) implements VertexConsumer {
        private void place(float x, float y, float z) {
            at.set(x, y, z).sub(body.chest).div(body.unit);
        }

        /** 1024 steps per block. */
        private static int steps(float blocks) {
            return Math.round(blocks * 1024.0F) & 0xFFFF;
        }

        private int color(int color) {
            return color == body.tint() ? body.settings << 16 | steps(at.z) : color;
        }

        @Override
        public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            place(x, y, z);
            out.addVertex(x, y, z, color(color), u, v, steps(at.y) << 16 | steps(at.x), light, nx, ny, nz);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            place(x, y, z);
            out.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            out.setUv1(steps(at.x), steps(at.y));
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return setColor(a << 24 | r << 16 | g << 8 | b);
        }

        @Override
        public VertexConsumer setColor(int color) {
            out.setColor(color(color));
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            out.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            out.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv3(float u, float v) {
            out.setUv3(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            out.setNormal(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            out.setLineWidth(width);
            return this;
        }
    }
}
