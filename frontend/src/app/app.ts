import { Component, signal, ChangeDetectionStrategy } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { GlobalErrorBannerComponent } from './shared/components/global-error-banner/global-error-banner.component';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, GlobalErrorBannerComponent],
  templateUrl: './app.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  styleUrl: './app.scss',
})
export class App {
  protected readonly title = signal('invoiceiq');
}
