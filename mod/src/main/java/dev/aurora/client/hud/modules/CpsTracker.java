package dev.aurora.client.hud.modules;

import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.Deque;

/** Counts mouse clicks in the last second by watching the button state every frame. */
public class CpsTracker {
    private final Deque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
    private boolean leftDown, rightDown;

    public void poll(MinecraftClient client) {
        long handle = client.getWindow().getHandle();
        boolean l = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean r = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        long now = System.currentTimeMillis();
        if (l && !leftDown && client.currentScreen == null) left.add(now);
        if (r && !rightDown && client.currentScreen == null) right.add(now);
        leftDown = l;
        rightDown = r;
        while (!left.isEmpty() && now - left.peekFirst() > 1000) left.pollFirst();
        while (!right.isEmpty() && now - right.peekFirst() > 1000) right.pollFirst();
    }

    public int left() { return left.size(); }
    public int right() { return right.size(); }
    public boolean leftDown() { return leftDown; }
    public boolean rightDown() { return rightDown; }
}
