import { HttpErrorResponse } from '@angular/common/http';

export function extractApiErrorMessage(err: unknown, fallback = 'Request failed'): string {
  if (err instanceof HttpErrorResponse) {
    if (err.status === 0) {
      return 'Unable to reach the server. Please verify the backend is running.';
    }
    const body = err.error as {
      detail?: string;
      message?: string;
      title?: string;
      fieldErrors?: Record<string, string>;
    } | null;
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
    if (err.status === 413) {
      return 'Uploaded file exceeds the maximum allowed size.';
    }
    if (err.status >= 500) {
      return 'A server error occurred. Please try again.';
    }
  }
  return fallback;
}
