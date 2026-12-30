package com.enderabdullah.aiconnect;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/** Client-only commands and OpenRouter chat service shared by Fabric and NeoForge. */
public final class AiCommands {
    private static final String ENDPOINT = "https://openrouter.ai/api/v1/chat/completions";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15)).build();
    private static final List<JsonObject> HISTORY = new ArrayList<>();
    private static final AtomicBoolean BUSY = new AtomicBoolean(false);

    private static Path configFile;
    private static String apiKey = "";
    private static String model = "openrouter/free";
    private static int session;

    private AiCommands() {}

    public static <S> void register(CommandDispatcher<S> dispatcher, Path configDirectory) {
        configFile = configDirectory.resolve("aiconnect.json");
        loadConfig();

        dispatcher.register(LiteralArgumentBuilder.<S>literal("ai")
                .executes(context -> {
                    Minecraft.getInstance().setScreen(new AiChatScreen());
                    return 1;
                })
                .then(RequiredArgumentBuilder.<S, String>argument("message", StringArgumentType.greedyString())
                        .executes(context -> {
                            ask(StringArgumentType.getString(context, "message"));
                            return 1;
                        })));

        dispatcher.register(textCommand("aikey", "key", value -> {
            apiKey = value.trim();
            saveConfig();
            tell("OpenRouter key saved in local config.");
        }));

        dispatcher.register(textCommand("aimodel", "model", value -> {
            model = value.trim();
            saveConfig();
            tell("OpenRouter model: " + model);
        }));

        dispatcher.register(LiteralArgumentBuilder.<S>literal("aiclear").executes(context -> {
            synchronized (HISTORY) {
                HISTORY.clear();
                session++;
            }
            tell("Conversation history cleared.");
            return 1;
        }));
    }

    private static <S> LiteralArgumentBuilder<S> textCommand(
            String command, String argument, java.util.function.Consumer<String> action) {
        return LiteralArgumentBuilder.<S>literal(command).then(
                RequiredArgumentBuilder.<S, String>argument(argument, StringArgumentType.greedyString())
                        .executes(context -> {
                            action.accept(StringArgumentType.getString(context, argument));
                            return 1;
                        }));
    }

    public static void askFromScreen(String message) {
        ask(message);
    }

    private static void ask(String text) {
        Minecraft minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null) return;
        if (apiKey.isBlank()) {
            tell("Set your key first: /aikey <OpenRouter key>");
            return;
        }
        if (!BUSY.compareAndSet(false, true)) {
            tell("Wait for the previous response to finish.");
            return;
        }

        String prompt = "You are a helpful Minecraft assistant. Reply briefly in the user's language. "
                + "You cannot execute actions. Read-only game context: Minecraft "
                + net.minecraft.SharedConstants.getCurrentVersion().getName()
                + "; dimension " + player.level().dimension().location()
                + "; position " + player.blockPosition().toShortString()
                + "; health " + player.getHealth()
                + "; held item " + player.getMainHandItem().getHoverName().getString() + ".";

        JsonArray messages = new JsonArray();
        messages.add(message("system", prompt));
        synchronized (HISTORY) {
            HISTORY.forEach(messages::add);
        }
        JsonObject userMessage = message("user", text);
        messages.add(userMessage);

        JsonObject payload = new JsonObject();
        payload.addProperty("model", model);
        payload.addProperty("max_tokens", 700);
        payload.add("messages", messages);

        final HttpRequest request;
        try {
            request = HttpRequest.newBuilder(URI.create(ENDPOINT))
                    .timeout(Duration.ofSeconds(90))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .header("X-Title", "AI-Connect-MC")
                    .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                    .build();
        } catch (IllegalArgumentException error) {
            BUSY.set(false);
            tell("Invalid request settings. Check your model name.");
            return;
        }

        final int requestSession;
        synchronized (HISTORY) {
            requestSession = session;
        }
        tell("[You] " + text);

        HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .whenComplete((response, error) -> minecraft.execute(() -> {
                    BUSY.set(false);
                    if (error != null) {
                        tell("OpenRouter connection failed: " + rootErrorName(error));
                        return;
                    }
                    if (response.statusCode() < 200 || response.statusCode() >= 300) {
                        tell("OpenRouter HTTP " + response.statusCode()
                                + ". Check API key, model availability and credits.");
                        return;
                    }
                    try {
                        JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
                        String reply = root.getAsJsonArray("choices").get(0).getAsJsonObject()
                                .getAsJsonObject("message").get("content").getAsString().trim();
                        synchronized (HISTORY) {
                            if (requestSession == session) {
                                HISTORY.add(userMessage);
                                HISTORY.add(message("assistant", reply));
                                while (HISTORY.size() > 20) HISTORY.remove(0);
                            }
                        }
                        tell("[AI] " + reply.replace("§", ""));
                    } catch (RuntimeException parseError) {
                        tell("OpenRouter returned an unsupported or empty response.");
                    }
                }));
    }

    private static JsonObject message(String role, String content) {
        JsonObject object = new JsonObject();
        object.addProperty("role", role);
        object.addProperty("content", content);
        return object;
    }

    private static String rootErrorName(Throwable error) {
        Throwable current = error;
        while (current.getCause() != null) current = current.getCause();
        return current.getClass().getSimpleName();
    }

    private static void tell(String text) {
        var player = Minecraft.getInstance().player;
        if (player != null) player.displayClientMessage(Component.literal(text), false);
    }

    private static void loadConfig() {
        try {
            Files.createDirectories(configFile.getParent());
            if (!Files.exists(configFile)) return;
            JsonObject config = JsonParser.parseString(Files.readString(configFile)).getAsJsonObject();
            if (config.has("key")) apiKey = config.get("key").getAsString();
            if (config.has("model")) model = config.get("model").getAsString();
        } catch (Exception error) {
            System.err.println("[AI-Connect-MC] Config read failed: "
                    + error.getClass().getSimpleName());
        }
    }

    private static void saveConfig() {
        try {
            Files.createDirectories(configFile.getParent());
            JsonObject config = new JsonObject();
            config.addProperty("key", apiKey);
            config.addProperty("model", model);
            Files.writeString(configFile, config.toString());
        } catch (IOException error) {
            tell("Could not save AI-Connect-MC settings.");
        }
    }
}
