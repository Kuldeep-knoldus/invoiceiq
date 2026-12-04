import { TestBed } from '@angular/core/testing';
import { describe, expect, it } from 'vitest';
import { PlatformOverviewComponent } from './platform-overview.component';

describe('PlatformOverviewComponent', () => {
  it('shows tech stack cards, opens integration table modal on info click, and keeps roadmap expansions closed', () => {
    TestBed.configureTestingModule({
      imports: [PlatformOverviewComponent],
    });
    const fixture = TestBed.createComponent(PlatformOverviewComponent);
    fixture.detectChanges();

    const component = fixture.componentInstance;
    expect(component.techModalOpen()).toBe(false);
    expect(component.techRoadmapOpen()).toBe(false);
    expect(component.featureRoadmapOpen()).toBe(false);
    expect(fixture.nativeElement.textContent).toContain('Spring Scheduler & Durable Job Processing');
    expect(fixture.nativeElement.querySelector('table')).toBeNull();

    const infoBtn = fixture.nativeElement.querySelector(
      'button[aria-label="Open full technology integration details"]',
    ) as HTMLButtonElement;
    infoBtn.click();
    fixture.detectChanges();

    expect(component.techModalOpen()).toBe(true);
    expect(fixture.nativeElement.querySelector('table')).not.toBeNull();
    expect(fixture.nativeElement.textContent).toContain('Technical Integration');
  });
});
