# UI Overhaul Plan: Vercel-Style with Sidebar

## Objective

Modernize the "Sh8t El5msa" platform frontend to a Vercel-inspired dashboard. The layout will shift from a top-nav card grid to a global collapsible sidebar with a top breadcrumb bar. The app features a high-fidelity Light/Dark mode, sleek feedback mechanisms, and placeholder support for enriched backend data.

## Tech Stack Requirements

- **Framework:** SvelteKit (Svelte 5 Runes)
- **Styling:** Tailwind CSS v4
- **Components:** shadcn-svelte (Vega style)
- **Theming:** `mode-watcher`
- **Notifications:** `svelte-sonner`

## Architecture: The Vercel Sidebar Layout

### 1. Global Shell (`src/routes/+layout.svelte`)

- Wrap the application in `<SidebarProvider>` and `<ModeWatcher />`.
- Introduce `<AppSidebar />` (`src/lib/components/app-sidebar.svelte`) containing:
  - Platform Branding.
  - Navigation: `Projects` (Dashboard), `New Project`, `Documentation`, `Global Settings`.
  - Footer: Light/Dark toggle and User Profile dropdown (Logout).
- Main content area should feature a sticky top bar with:
  - `<SidebarTrigger />`.
  - `<Breadcrumbs />` (Context-aware, e.g., `Apps / my-app-name / logs`).
  - `<Toaster />`.

### 2. App-Specific Context (`src/routes/apps/[id]/+layout.svelte`)

- Create a nested layout to provide a local header for a specific app.
- This layout handles fetching the base `AppDetailsDto`.
- Navigation within an app is handled by `<Tabs>`:
  - `Overview` (`/apps/[id]`)
  - `Deployments` (`/apps/[id]/deployments`)
  - `Logs` (`/apps/[id]/logs`)
  - `Settings` (`/apps/[id]/settings` - New route)

## UI/UX Enhancements

### 3. Dashboard (`src/routes/apps/+page.svelte`)

- Replace current cards with a minimalist Project List.
- Each row shows: Name, Branch, Uptime Status (Indicator dot), and Last Updated.
- **Loading State:** Use `Skeleton` cards that mimic the project list structure.

### 4. Overview & Environment Variables

- **Overview:** Compact summary of the current deployment, repository, and production URL.
- **Env Vars:** Refine into a cleaner table. Values are obfuscated by default (`••••••••`) with a "Reveal" icon. Copy-to-clipboard integration.

### 5. Deployment History (`src/routes/apps/[id]/deployments/+page.svelte`)

- Table-based view showing deployment status, trigger, and creation date.
- **Placeholders:** Add columns/cards for `Commit Message`, `Author`, and `Duration` (add placeholders for missing info from `generated.ts`). These should show "N/A" or a placeholder state until the backend provides them.

### 6. Theme-Aware Log Viewer (`src/lib/components/log-viewer.svelte`)

- Extract log streaming logic into this component.
- **Design:** Instead of a hardcoded dark terminal, use a "Glassmorphic" container that adapts to the theme.
- **Light Mode:** Subtle gray background, dark text, vibrant status colors.
- **Dark Mode:** Deep black/gray background, light text.

### 7. Settings & Safety (`src/routes/apps/[id]/settings/+page.svelte`)

- Move "Delete App" to this new route.
- Use `<AlertDialog>` for destructive actions. Require the user to type the app name to confirm deletion (standard Vercel/GitHub pattern).

## Implementation Sequence (For the Agent)

1.  **Dependencies:** `bun add svelte-sonner mode-watcher`.
2.  **shadcn-svelte Components:** Add `sidebar`, `breadcrumb`, `tabs`, `skeleton`, `dropdown-menu`, `alert-dialog`, `dialog`.
3.  **Theming:** Update `src/routes/layout.css` and `+layout.svelte` for Dark Mode.
4.  **Sidebar & Header:** Implement the new global layout shell.
5.  **Nested App Layout:** Move app-specific navigation into `src/routes/apps/[id]/+layout.svelte`.
6.  **Refactor Page Views:** Update existing routes to fit the new aesthetic and use `toast` instead of local error variables.
7.  **Log Viewer:** Create the theme-aware `LogViewer.svelte` component.
8.  **New Settings Route:** Implement the deletion flow in `/settings`.

## Final Polish

- Ensure all transitions are smooth (use `tw-animate-css`).
- Breadcrumbs should be dynamic based on the route.
- All primary actions (Redeploy, Delete, Save Env Var) must trigger appropriate success/error Toasts.

---

use relative times instead of absolute datetimes
as we switch tabs in apps endpoint. the header having app title etc shouldn't be reloaded / rerendered this is kinda of bad ux
get app deployments is broken, it seems like it doesnt send a request to deployment endpoint even