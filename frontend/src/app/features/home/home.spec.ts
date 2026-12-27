import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Home } from './home';

describe('Home', () => {
  let httpTesting: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Home],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();
    httpTesting = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTesting.verify();
  });

  it('should show the API as online when health returns UP', () => {
    const fixture = TestBed.createComponent(Home);
    fixture.detectChanges();

    httpTesting.expectOne('/actuator/health').flush({ status: 'UP' });
    fixture.detectChanges();

    const status = fixture.nativeElement.querySelector('[data-testid="api-status"]') as HTMLElement;
    expect(status.textContent).toContain('API conectada');
  });

  it('should show the API as offline when the request fails', () => {
    const fixture = TestBed.createComponent(Home);
    fixture.detectChanges();

    httpTesting
      .expectOne('/actuator/health')
      .flush('indisponível', { status: 503, statusText: 'Service Unavailable' });
    fixture.detectChanges();

    const status = fixture.nativeElement.querySelector('[data-testid="api-status"]') as HTMLElement;
    expect(status.textContent).toContain('API indisponível');
  });

  it('should check the API again when the retry button is clicked', () => {
    const fixture = TestBed.createComponent(Home);
    fixture.detectChanges();
    httpTesting.expectOne('/actuator/health').flush({ status: 'UP' });
    fixture.detectChanges();

    const button = fixture.nativeElement.querySelector(
      '[data-testid="retry-button"]',
    ) as HTMLButtonElement;
    button.click();

    httpTesting.expectOne('/actuator/health').flush({ status: 'UP' });
    fixture.detectChanges();

    const status = fixture.nativeElement.querySelector('[data-testid="api-status"]') as HTMLElement;
    expect(status.textContent).toContain('API conectada');
  });
});
