We are building a Kubernetes terminal gateway using Hono and `@hono/node-ws`. 
The service is a WebSocket gateway that executes commands inside a target pod using the `@kubernetes/client-node` `Exec` handler.

## Backend Stack (`src/terminal.ts`)
- Hono with `@hono/node-server` and `@hono/node-ws`.
- Uses `stream.PassThrough()` for stdin, stdout, and stderr.
- `k8sExec.exec` runs with `tty: true` to support full terminal interactions.
- Current Status: Working and tested successfully via `wscat` on port 3002.

## Next Step: Frontend Integration
- Build a client page using `@xterm/xterm`, `@xterm/addon-attach`, and `@xterm/addon-fit`.
- The page needs to extract `pod`, `ns`, and `entry` from the URL parameters, mount the terminal DOM element, and attach the WebSocket seamlessly.
EOF
- Look at "services/frontend" and see how it's built. Add the new page where it's approptiate. Use the same technologies used (ts and sevelte). DON'T change any of the existing frontend files