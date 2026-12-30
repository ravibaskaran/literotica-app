# LitApp in OpenCode

Follow [project rules](AGENTS.md). Start with [the handoff](docs/delivery/HANDOFF.md), [open work](docs/delivery/BACKLOG.md) and [release checks](docs/delivery/READINESS.md). Use [the toolchain](docs/delivery/TOOLCHAIN.md) for builds and evidence.

Native sign-in lasts for this app session unless the user ticks **Save my login on this device**, which stores only the session token in the OS-encrypted vault and revalidates it after restart. Preserve an active session. Never store or replay passwords, automate challenges or write to the website. Keep host, device and live results separate. Ask before installing, changing settings, deleting files, committing, pushing or distributing a build.
