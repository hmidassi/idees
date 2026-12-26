import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Api, Personne, euros, messageErreur, nombre } from './api';

@Component({
  selector: 'app-personnes',
  imports: [FormsModule, RouterLink],
  template: `
    <h2>Personnes</h2>
    <ul class="liste">
      @for (p of personnes(); track p.id) {
        <li>
          <a [routerLink]="['/personnes', p.id]">{{ p.nom }}</a>
          <small>{{ p.trancheAge || '' }} · budget habituel {{ euros(p.budgetHabituel) }}</small>
        </li>
      } @empty {
        <li class="vide">Aucune fiche pour l'instant.</li>
      }
    </ul>

    <form class="carte-form" (ngSubmit)="creer()">
      <h3>Nouvelle personne</h3>
      <label>Nom <input name="nom" [(ngModel)]="nom" required /></label>
      <label>Budget habituel (€) <input name="budget" type="number" min="0" step="1" [(ngModel)]="budget" /></label>
      <button type="submit" [disabled]="!nom.trim()">Ajouter</button>
      @if (erreur()) {
        <p role="alert">{{ erreur() }}</p>
      }
    </form>
  `,
})
export class Personnes {
  private readonly api = inject(Api);
  protected readonly personnes = signal<Personne[]>([]);
  protected readonly erreur = signal('');
  protected readonly euros = euros;
  protected nom = '';
  protected budget: number | string | null = null;

  constructor() {
    this.charger();
  }

  protected creer(): void {
    this.erreur.set('');
    this.api
      .creerPersonne({ nom: this.nom, budgetHabituel: nombre(this.budget), trancheAge: null, notes: '' })
      .subscribe({
        next: () => {
          this.nom = '';
          this.budget = null;
          this.charger();
        },
        error: (e) => this.erreur.set(messageErreur(e)),
      });
  }

  private charger(): void {
    this.api.personnes().subscribe((p) => this.personnes.set(p));
  }
}
