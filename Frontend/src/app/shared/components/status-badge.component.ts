import { Component, Input } from '@angular/core';
import { statusBadgeClass, statusLabel } from '../../core/utils/format';

@Component({
  selector: 'app-status-badge',
  standalone: true,
  template: `<span class="status-badge" [class]="badgeClass">{{ label }}</span>`
})
export class StatusBadgeComponent {
  @Input() status?: string | null;

  get badgeClass(): string {
    return statusBadgeClass(this.status);
  }

  get label(): string {
    return statusLabel(this.status);
  }
}
