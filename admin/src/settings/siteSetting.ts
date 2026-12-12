// github repo url
export const GITHUB_URL = ((import.meta as any).env?.VITE_REPO_URL as string | undefined)?.trim() || '';

// docs url
export const DOC_URL = ((import.meta as any).env?.VITE_DOC_URL as string | undefined)?.trim() || '';

// site url
export const SITE_URL = ((import.meta as any).env?.VITE_SITE_URL as string | undefined)?.trim() || '';
