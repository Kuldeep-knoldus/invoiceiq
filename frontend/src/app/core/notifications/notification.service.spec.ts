import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { NotificationService } from './notification.service';

describe('NotificationService', () => {
  let service: NotificationService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(NotificationService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('keeps header unreadCount and pageItems in sync when markRead is called', () => {
    service.loadPage(0);
    const listReq = httpMock.expectOne('/api/v1/notifications?page=0&size=20');
    listReq.flush({
      content: [
        {
          id: 'n-1',
          notificationType: 'INVOICE_NEEDS_REVIEW',
          title: 'Review',
          body: 'Needs review',
          createdAt: '2026-12-04T07:00:00Z',
          readAt: null,
        },
        {
          id: 'n-2',
          notificationType: 'INVOICE_INVALID',
          title: 'Invalid',
          body: 'Invalid file',
          createdAt: '2026-12-04T06:00:00Z',
          readAt: null,
        },
      ],
      number: 0,
      size: 20,
      totalElements: 2,
      totalPages: 1,
    });

    expect(service.unreadCount()).toBe(2);
    expect(service.pageItems().filter((n) => !n.readAt).length).toBe(2);

    service.markRead('n-1').subscribe();
    const readReq = httpMock.expectOne('/api/v1/notifications/n-1/read');
    expect(readReq.request.method).toBe('POST');
    readReq.flush({
      id: 'n-1',
      notificationType: 'INVOICE_NEEDS_REVIEW',
      title: 'Review',
      body: 'Needs review',
      createdAt: '2026-12-04T07:00:00Z',
      readAt: '2026-12-04T07:05:00Z',
    });

    expect(service.unreadCount()).toBe(1);
    expect(service.headerNotifications().find((n) => n.id === 'n-1')?.readAt).toBeTruthy();
    expect(service.pageItems().find((n) => n.id === 'n-1')?.readAt).toBeTruthy();
  });
});
