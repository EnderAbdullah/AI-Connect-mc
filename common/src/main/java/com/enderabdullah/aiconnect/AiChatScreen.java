package com.enderabdullah.aiconnect;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Small, low-overhead chat input screen shared by both loaders. */
public final class AiChatScreen extends Screen {
    private EditBox input;

    public AiChatScreen() {
        super(Component.literal("AI-Connect-MC"));
    }

    @Override
    protected void init() {
        int x = width / 2 - 150;
        input = new EditBox(font, x, height / 2 - 10, 300, 20, Component.literal("Message"));
        input.setMaxLength(2000);
        input.setHint(Component.literal("Ask your Minecraft assistant..."));
        addRenderableWidget(input);
        addRenderableWidget(Button.builder(Component.literal("Send"), button -> send())
                .bounds(x, height / 2 + 18, 145, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Close"), button -> onClose())
                .bounds(x + 155, height / 2 + 18, 145, 20).build());
        setInitialFocus(input);
    }

    private void send() {
        String message = input.getValue().trim();
        if (!message.isEmpty()) {
            AiCommands.askFromScreen(message);
            input.setValue("");
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xC0101010);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 48, 0xFFFFFF);
        graphics.drawCenteredString(font, Component.literal("OpenRouter assistant"), width / 2,
                height / 2 - 30, 0xAAAAAA);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
