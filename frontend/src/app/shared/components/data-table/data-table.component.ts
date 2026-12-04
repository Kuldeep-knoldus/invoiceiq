import { ChangeDetectionStrategy, Component } from '@angular/core';

@Component({
  selector: 'app-data-table',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="iq-table-wrap">
      <table class="iq-table">
        <thead>
          <ng-content select="[table-head]" />
        </thead>
        <tbody>
          <ng-content select="[table-body]" />
        </tbody>
      </table>
    </div>
  `,
})
export class DataTableComponent {}
