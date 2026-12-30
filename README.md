# AI-Connect-MC

A client-side Minecraft assistant powered by OpenRouter.

## Supported builds
- Minecraft 1.20.1 + Fabric (Java 17)
- Minecraft 1.21.1 + NeoForge (Java 21)

## Phase 1 features
- In-game assistant screen: `/ai`
- Direct chat command: `/ai <message>`
- OpenRouter Chat Completions API
- Local key and model settings: `/aikey <key>`, `/aimodel <provider/model>`
- Clear conversation: `/aiclear`
- Read-only game context: dimension, position, health and held item

The API key is stored locally in the Minecraft config directory as `aiconnect.json`. Never commit or share it. This is a client-side mod. It does not send the key to a multiplayer server.

## Build
GitHub Actions builds each loader independently and uploads two JAR artifacts. You can also build locally from each subdirectory with Gradle:
`cd fabric && gradle build`
`cd neoforge && gradle build`

## Safety and roadmap
The assistant currently answers questions and receives read-only context. It cannot execute arbitrary commands or control the player. Validated agent actions and the in-world companion are planned for later phases.

License: MIT.
