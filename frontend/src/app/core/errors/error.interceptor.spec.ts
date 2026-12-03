import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { errorInterceptor } from './error.interceptor';
import { GlobalErrorService } from './global-error.service';

describe('errorInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;
  let globalErrors: GlobalErrorService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
    globalErrors = TestBed.inject(GlobalErrorService);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('pushes ProblemDetail errors to GlobalErrorService', () => {
    let caught = false;
    http.get('/api/v1/vendors').subscribe({
      error: () => {
        caught = true;
      },
    });

    httpMock
      .expectOne('/api/v1/vendors')
      .flush(
        { detail: 'Database temporarily unavailable' },
        { status: 503, statusText: 'Service Unavailable' },
      );

    expect(caught).toBe(true);
    expect(globalErrors.errors().length).toBe(1);
    expect(globalErrors.errors()[0].title).toBe('Server Error');
    expect(globalErrors.errors()[0].message).toBe('Database temporarily unavailable');
  });
});
