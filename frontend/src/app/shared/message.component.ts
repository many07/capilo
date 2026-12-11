import { Component, input } from '@angular/core';

/** Success or error message box. */
@Component({
  selector: 'app-message',
  template: `
    @if (text()) {
      <p class="message" [class.error]="kind() === 'error'" [class.success]="kind() === 'success'" role="status">
        {{ text() }}
      </p>
    }
  `,
})
export class MessageComponent {
  readonly text = input<string | null | undefined>('');
  readonly kind = input<'error' | 'success' | 'info'>('error');
}
