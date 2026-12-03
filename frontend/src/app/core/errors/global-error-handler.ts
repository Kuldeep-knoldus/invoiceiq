import { ErrorHandler, Injectable, inject } from '@angular/core';
import { GlobalErrorService } from './global-error.service';

@Injectable()
export class GlobalErrorHandler implements ErrorHandler {
  private readonly globalErrors = inject(GlobalErrorService);

  handleError(error: unknown): void {
    console.error('Unhandled application error:', error);
    const message =
      error instanceof Error && error.message
        ? error.message
        : 'An unexpected application error occurred.';
    this.globalErrors.show(message, 'Unexpected Error');
  }
}
