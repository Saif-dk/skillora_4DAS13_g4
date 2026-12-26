import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-loading-state',
  standalone: true,
  template: `
    <div class="loading-panel">
      <span class="spinner"></span>
      <p>{{ label }}</p>
    </div>
  `
})
export class LoadingStateComponent {
  @Input() label = 'Loading…';
}
