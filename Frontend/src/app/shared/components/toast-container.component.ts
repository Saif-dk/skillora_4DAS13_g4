import { Component, inject } from '@angular/core';
import { ToastService } from '../../core/services/toast.service';

@Component({
  selector: 'app-toast-container',
  standalone: true,
  template: `
    <div class="toast-stack" aria-live="polite" aria-atomic="true">
      @for (msg of toast.messages(); track msg.id) {
        <div class="toast" [class]="msg.kind">
          <span>{{ msg.text }}</span>
          <button type="button" (click)="toast.dismiss(msg.id)" aria-label="Dismiss notification">&times;</button>
        </div>
      }
    </div>
  `
})
export class ToastContainerComponent {
  toast = inject(ToastService);
}
