export type tokenBody = {
    userId: string;
    namespace: string;
    deploymentName: string;
    containerName: string;
    entry: string;
};

export type TerminalTokenPayload = tokenBody & {
    jti: string;
};
