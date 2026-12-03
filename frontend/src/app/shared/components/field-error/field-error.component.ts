import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { AbstractControl } from '@angular/forms';

@Component({
  selector: 'app-field-error',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (control().invalid && (control().touched || control().dirty)) {
      <p class="m-0 mt-1 text-[11px] text-error" role="alert">
        @if (control().hasError('required')) {
          {{ label() }} is required.
        } @else if (control().hasError('email')) {
          Enter a valid email address.
        } @else if (control().hasError('minlength')) {
          {{ label() }} must be at least
          {{ control().getError('minlength').requiredLength }} characters.
        } @else if (control().hasError('maxlength')) {
          {{ label() }} must be at most
          {{ control().getError('maxlength').requiredLength }} characters.
        } @else if (control().hasError('min')) {
          {{ label() }} must be at least {{ control().getError('min').min }}.
        } @else if (control().hasError('pattern')) {
          {{ patternHint() || label() + ' format is invalid.' }}
        } @else {
          {{ label() }} is invalid.
        }
      </p>
    }
  `,
})
export class FieldErrorComponent {
  readonly control = input.required<AbstractControl>();
  readonly label = input.required<string>();
  readonly patternHint = input<string>('');
}
