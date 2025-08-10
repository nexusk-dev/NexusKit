# NexusKit

![Java CI with Maven](https://github.com/nexuskdev/NexusKit/actions/workflows/maven.yml/badge.svg)
[![Latest Release](https://img.shields.io/github/v/release/nexuskdev/NexusKit?style=flat-square)](https://github.com/nexuskdev/NexusKit/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg?style=flat-square)](https://opensource.org/licenses/MIT)
[![Discord](https://img.shields.io/discord/YOUR_DISCORD_ID?label=Discord&logo=discord&style=flat-square)](https://discord.gg/YOUR_INVITE_CODE)

**NexusKit is a modern, modular, and highly configurable toolkit for Velocity proxies, proudly developed by the [nexuskdev](https://github.com/nexuskdev) team. It's designed from the ground up to enhance player experience and streamline multi-server management.**

Whether you're running a small network or a large-scale community, NexusKit provides a solid foundation of essential features, with the flexibility to grow alongside your server.

---

## ✨ Core Features

*   🚀 **Truly Modular Architecture**: Every feature is an independent module. Only enable what you need, keeping your proxy lightweight and clean.
*   ⚙️ **Highly Configurable**: Nearly every aspect, from messages to reward logic, can be customized via simple `.yml` files. No hard-coded values!
*   🏠 **Lobby / Hub System**: Instantly send players to your hub servers with simple commands like `/hub` or `/lobby`.
*   📅 **Daily Sign-In**: Encourage player loyalty with a daily sign-in system that tracks total and consecutive streaks, complete with customizable milestone rewards.
*   🎁 **Reward System (Coming Soon)**: A flexible system for creating online-time rewards, event giveaways, and more.
*   🔀 **Database Support**: Out-of-the-box support for **SQLite** (for simple setups) and **MySQL** (for multi-proxy networks), powered by the rock-solid HikariCP connection pool.

## 💡 Design Philosophy

NexusKit is built on a few key principles:

*   **High Cohesion, Low Coupling**: Modules are self-contained and don't interfere with each other. Adding a new feature won't break existing ones.
*   **Performance First**: All database and network operations are handled asynchronously to prevent any lag on the proxy's main thread.
*   **Developer Friendly**: The modular design makes it incredibly easy to extend NexusKit with new, custom features.

## 🗺️ Roadmap

We have a clear vision for the future of NexusKit. Our current development plan includes:

*   **v1.0**: Core framework, Lobby Module, Sign-In Module.
*   **v1.1**: Advanced Reward System (Online time rewards).
*   **v1.2**: Global Chat / Cross-Server Messaging Module.
*   **v1.3**: AFK Detection Module.
*   ...and many more based on community feedback!

## 🚀 Getting Started

1.  Download the latest version from the [Releases](https://github.com/nexuskdev/NexusKit/releases) page.
2.  Place the `NexusKit-x.x.x.jar` file into your Velocity `plugins` folder.
3.  Restart your Velocity proxy. The default configuration files will be generated in `/plugins/NexusKit/`.
4.  Customize the `config.yml` and the files in the `modules` directory to your liking.
5.  Enjoy!

## 🤝 Contributing

We welcome contributions of all kinds! If you have a feature request, a bug report, or want to contribute code, please feel free to:

*   Open an [Issue](https://github.com/nexuskdev/NexusKit/issues).
*   Submit a [Pull Request](https://github.com/nexuskdev/NexusKit/pulls).

## 📄 License

This project is licensed under the MIT License. See the [LICENSE](LICENSE) file for details.