import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-forbidden-page',
  imports: [RouterLink],
  template: `
    <h1>Acceso denegado</h1>
    <p>No tienes permiso para ver esta página.</p>
    <a routerLink="/ingresar">Volver al inicio</a>
  `,
})
export class ForbiddenPage {}
