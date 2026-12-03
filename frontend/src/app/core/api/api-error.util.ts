import { HttpErrorResponse } from '@angular/common/http';

export function extractApiErrorMessage(err: unknown, fallback = 'Request failed'): string {
  if (err instanceof HttpErrorResponse) {
    const body = err.error as { detail?: string; message?: string; fieldErrors?: Record<string, string> } | null;
    if (body?.fieldErrors) {
      const firstField = Object.entries(body.fieldErrors)[0];
      if (firstField) {
        return `${firstField[0]}: ${firstField[1]}`;
      }
    }
    if (body?.detail) {
      return body.detail;
    }
    if (body?.message) {
      return body.message;
    }
    if (err.status === 401) {
      return 'Authentication required. Please sign in again.';
    }
    if (err.status === 403) {
      return 'You do not have permission to perform this action.';
    }
  }
  return fallback;
}
