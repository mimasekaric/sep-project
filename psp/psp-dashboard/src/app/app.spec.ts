import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { App } from './app';

describe('App', () => {
  beforeEach(async () => {
    sessionStorage.clear();
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([]), provideHttpClient()],
    }).compileComponents();
  });

  it('should create the app', () => {
    const fixture = TestBed.createComponent(App);
    expect(fixture.componentInstance).toBeTruthy();
  });

  it('should show the brand and no account menu when logged out', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('.brand')?.textContent).toContain('PSP Dashboard');
    expect(compiled.querySelector('.account')).toBeNull();
  });

  it('should keep the portal menu hidden until the MFA step is done', async () => {
    sessionStorage.setItem(
      'psp-dashboard-session',
      JSON.stringify({
        token: 't',
        expiresAt: new Date(Date.now() + 60_000).toISOString(),
        step: 'MFA_VERIFY',
        user: { username: 'parking-admin', role: 'CLIENT', clientId: 1, clientName: 'Online Parking',
          mustChangePassword: false, mfaEnabled: true },
      }),
    );
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('.account')).not.toBeNull();
    expect(compiled.querySelector('.nav')).toBeNull();
  });
});
