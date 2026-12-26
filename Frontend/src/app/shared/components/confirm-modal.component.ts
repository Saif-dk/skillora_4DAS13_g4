import { Component, EventEmitter, Input, Output } from '@angular/core';

@Component({
  selector: 'app-confirm-modal',
  standalone: true,
  template: `
    @if (open) {
      <div class="modal-backdrop" (click)="cancelled.emit()">
        <div class="modal-card" (click)="$event.stopPropagation()" role="dialog" aria-modal="true">
          <div class="modal-header">
            <h2>{{ title }}</h2>
            <button type="button" class="modal-close" (click)="cancelled.emit()">&times;</button>
          </div>
          <p class="muted" style="font-size: 15px; line-height: 1.6;">{{ message }}</p>
          <div class="form-actions">
            <button type="button" class="btn btn-outline" (click)="cancelled.emit()" [disabled]="busy">
              {{ cancelLabel }}
            </button>
            <button
              type="button"
              class="btn"
              [class]="danger ? 'btn-danger-solid' : 'btn-primary'"
              (click)="confirmed.emit()"
              [disabled]="busy"
            >
              {{ busy ? 'Working…' : confirmLabel }}
            </button>
          </div>
        </div>
      </div>
    }
  `
})
export class ConfirmModalComponent {
  @Input() open = false;
  @Input() title = 'Confirm action';
  @Input() message = 'Are you sure you want to continue?';
  @Input() confirmLabel = 'Confirm';
  @Input() cancelLabel = 'Cancel';
  @Input() danger = false;
  @Input() busy = false;
  @Output() confirmed = new EventEmitter<void>();
  @Output() cancelled = new EventEmitter<void>();
}
