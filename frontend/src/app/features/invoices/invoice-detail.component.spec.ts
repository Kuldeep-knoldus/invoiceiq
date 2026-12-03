import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { InvoiceDetailComponent } from './invoice-detail.component';

describe('InvoiceDetailComponent', () => {
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    vi.spyOn(URL, 'createObjectURL').mockReturnValue('blob:mock-invoice-doc');
    vi.spyOn(URL, 'revokeObjectURL').mockImplementation(() => {});

    await TestBed.configureTestingModule({
      imports: [InvoiceDetailComponent],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { paramMap: { get: () => 'inv-123' } } },
        },
      ],
    }).compileComponents();

    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    vi.restoreAllMocks();
  });

  it('fetches and renders an iframe preview for PDF invoices', async () => {
    const fixture = TestBed.createComponent(InvoiceDetailComponent);
    fixture.detectChanges();

    httpMock.expectOne('/api/v1/invoices/inv-123').flush({
      id: 'inv-123',
      organizationId: 'org-1',
      vendorId: null,
      documentId: 'doc-1',
      originalFilename: 'invoice.pdf',
      contentType: 'application/pdf',
      sizeBytes: 1024,
      documentScanStatus: 'CLEAN',
      invoiceNumber: 'INV-100',
      invoiceDate: '2026-12-01',
      dueDate: '2026-12-31',
      currencyCode: 'INR',
      totalAmount: 500,
      status: 'READY_FOR_APPROVAL',
      sourceType: 'UPLOAD',
      uploadedBy: 'u-1',
      version: 1,
      createdAt: '2026-12-01T00:00:00Z',
      updatedAt: '2026-12-01T00:00:00Z',
    });
    httpMock.expectOne('/api/v1/invoices/inv-123/extraction').flush(null);
    httpMock
      .expectOne('/api/v1/invoices/inv-123/document')
      .flush(new Blob(['%PDF'], { type: 'application/pdf' }));
    httpMock.expectOne('/api/v1/purchase-orders?size=100').flush({
      content: [],
      totalElements: 0,
      totalPages: 0,
      size: 100,
      number: 0,
    });

    await fixture.whenStable();
    fixture.detectChanges();

    const iframe = (fixture.nativeElement as HTMLElement).querySelector('iframe');
    expect(iframe).not.toBeNull();
    expect(iframe?.getAttribute('title')).toBe('invoice.pdf');

    fixture.destroy();
    expect(URL.revokeObjectURL).toHaveBeenCalledWith('blob:mock-invoice-doc');
  });
});
