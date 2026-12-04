import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { describe, expect, it } from 'vitest';
import { CardComponent } from '../card/card.component';
import { DataTableComponent } from '../data-table/data-table.component';
import { ModalComponent } from '../modal/modal.component';
import { PageHeaderComponent } from '../page-header/page-header.component';

@Component({
  standalone: true,
  imports: [CardComponent, DataTableComponent, ModalComponent, PageHeaderComponent],
  template: `
    <app-page-header title="Test Page" subtitle="Sub">
      <button type="button">Action</button>
    </app-page-header>
    <app-card title="Card Title" subtitle="Card Sub">Body Content</app-card>
    <app-data-table>
      <tr table-head>
        <th>Col</th>
      </tr>
      <ng-container table-body>
        <tr>
          <td>Val</td>
        </tr>
      </ng-container>
    </app-data-table>
    @if (open) {
      <app-modal title="Modal Title" (closed)="open = false">Modal Body</app-modal>
    }
  `,
})
class HostComponent {
  open = true;
}

describe('Shared UI components', () => {
  it('renders page header, card, data table, and closes modal on backdrop click', () => {
    TestBed.configureTestingModule({
      imports: [HostComponent],
    });
    const fixture = TestBed.createComponent(HostComponent);
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('Test Page');
    expect(text).toContain('Card Title');
    expect(text).toContain('Val');
    expect(text).toContain('Modal Body');

    const dialog = fixture.nativeElement.querySelector('[role="dialog"]') as HTMLElement;
    dialog.click();
    fixture.detectChanges();
    expect(fixture.componentInstance.open).toBe(false);
  });
});
