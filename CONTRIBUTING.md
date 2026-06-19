# General guidelines while contributing

- When writing yaml files, always use `.yml` format. We'll standardize this
- When creating helm configuration files, always name them `helm.yml`

# Frontend

- Always follow best Svelte 5 practices
- When using a new route from backend
  - Create a `+server.ts` handler in exact backend path
  - Create a handler in `src/lib/api/apps.ts` or similar
  - Use the handler above in pages
- If adding new UI, align with current code themes and use existing components / shadcn components if possible before crafting custom components
