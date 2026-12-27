const silent = (): void => {};
export const createLogger = (): Record<'debug' | 'info' | 'warn' | 'error', () => void> => ({ debug: silent, info: silent, warn: silent, error: silent });
