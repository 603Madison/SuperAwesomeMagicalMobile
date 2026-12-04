# App compatibility config format

`app_compat_config.proto` is copied unchanged from GrapheneOS's AppCompatConfig repository
(`generator/proto/app_compat_config.proto`, commit `d48a1d338f8a248902589f1de7240fb5a6c611e9`).
It's MIT-licensed (see `LICENSE`). The sandboxed Google Play port (D53) needs it to build
`framework-protos`. We don't ship a config holder (`org.superawesomemagical.AppCompatConfig`), so
the framework logs that it's missing and keeps every app on its default settings.
