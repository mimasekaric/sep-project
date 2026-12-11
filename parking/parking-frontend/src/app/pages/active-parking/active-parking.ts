import { DatePipe } from '@angular/common';
import { Component, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ParkingApi, errorMessage } from '../../core/api.service';
import { Session } from '../../core/models';

@Component({
  selector: 'app-active-parking',
  imports: [DatePipe, RouterLink],
  template: `
    <h1>Active parking</h1>
    @for (s of sessions(); track s.id) {
      <div class="card">
        <strong>{{ s.licensePlate }}</strong> – {{ s.zoneName }}<br />
        From {{ s.startTime | date: 'HH:mm' }} until {{ s.endTime | date: 'HH:mm, d.M.y' }}<br />
        Time left: <strong>{{ timeLeft(s.endTime) }}</strong>
      </div>
    } @empty {
      <p>No active parking. <a routerLink="/parking">Start parking</a></p>
    }
    @if (error()) {
      <p class="error">{{ error() }}</p>
    }
  `,
})
export class ActiveParkingPage implements OnInit, OnDestroy {
  private readonly api = inject(ParkingApi);

  protected readonly sessions = signal<Session[]>([]);
  protected readonly error = signal('');
  /** Current time, changed every second so the "time left" counts down. */
  private readonly now = signal(Date.now());
  private timer?: ReturnType<typeof setInterval>;

  ngOnInit(): void {
    this.load();
    this.timer = setInterval(() => {
      this.now.set(Date.now());
      // a session just ended - load the list again so it disappears
      if (this.sessions().some((s) => new Date(s.endTime).getTime() <= this.now())) {
        this.load();
      }
    }, 1000);
  }

  ngOnDestroy(): void {
    clearInterval(this.timer);
  }

  private load(): void {
    this.api.activeSessions().subscribe({
      next: (sessions) => this.sessions.set(sessions),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  /** "1 h 05 min 09 s" */
  protected timeLeft(endTime: string): string {
    const seconds = Math.max(0, Math.floor((new Date(endTime).getTime() - this.now()) / 1000));
    const h = Math.floor(seconds / 3600);
    const m = Math.floor((seconds % 3600) / 60);
    const s = seconds % 60;
    return `${h} h ${String(m).padStart(2, '0')} min ${String(s).padStart(2, '0')} s`;
  }
}
