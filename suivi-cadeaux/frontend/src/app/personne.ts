import { Component, inject, input, signal, effect } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Api, Occasion, Resume, SaisiePersonne, dateFr, euros, messageErreur, nombre } from './api';

@Component({
  selector: 'app-personne',
  imports: [FormsModule, RouterLink],
  template: `
    <p><a routerLink="/personnes">← Personnes</a></p>
    @if (saisie(); as s) {
      <form class="carte-form" (ngSubmit)="enregistrer()">
        <h2>{{ titre() }}</h2>
        <label>Nom <input name="nom" [(ngModel)]="s.nom" required /></label>
        <label>Tranche d'âge <input name="age" [(ngModel)]="s.trancheAge" placeholder="ex. 60-70 ans" /></label>
        <label
          >Budget habituel (€)
          <input name="budget" type="number" min="0" step="1" [(ngModel)]="s.budgetHabituel"
        /></label>
        <label
          >Notes (goûts, besoins, contraintes)
          <textarea name="notes" rows="4" [(ngModel)]="s.notes"></textarea>
          <small class="aide"
            >Ces notes seront envoyées au fournisseur d'IA pour les suggestions (sans le nom). N'y mets
            pas de données sensibles (santé, adresse…).</small
          >
        </label>
        <div class="actions">
          <button type="submit">Enregistrer</button>
          <button type="button" class="danger" (click)="supprimer()">Supprimer…</button>
        </div>
        @if (message()) {
          <p role="status">{{ message() }}</p>
        }
      </form>

      <h3>Occasions et cadeaux</h3>
      <ul class="liste">
        @for (c of cibles(); track c.id) {
          <li>
            <a [routerLink]="['/cibles', c.id]">{{ c.occasion }} {{ c.annee }}</a>
            <small
              >{{ dateFr(c.date) }} · {{ c.offerts }} offert(s), {{ c.engages }} en cours,
              {{ c.idees }} idée(s)</small
            >
          </li>
        } @empty {
          <li class="vide">Aucune occasion ouverte pour cette personne.</li>
        }
      </ul>

      @if (occasionsLiees().length) {
        <form class="carte-form ligne" (ngSubmit)="ouvrir()">
          <label
            >Occasion
            <select name="occasion" [(ngModel)]="occasionChoisie">
              @for (o of occasionsLiees(); track o.id) {
                <option [ngValue]="o.id">{{ o.libelle }}</option>
              }
            </select>
          </label>
          <label>Année <input name="annee" type="number" [(ngModel)]="annee" /></label>
          <button type="submit">Ouvrir</button>
        </form>
        <small class="aide">Pour saisir après coup les cadeaux d'une année passée (ex. Noël 2026).</small>
      } @else {
        <p class="vide">
          Rattache cette personne à une occasion depuis la page
          <a routerLink="/occasions">Occasions</a>.
        </p>
      }
    }
  `,
})
export class PersonneDetail {
  private readonly api = inject(Api);
  private readonly router = inject(Router);
  readonly id = input.required<string>();

  protected readonly saisie = signal<SaisiePersonne | null>(null);
  protected readonly titre = signal('');
  protected readonly cibles = signal<Resume[]>([]);
  protected readonly occasionsLiees = signal<Occasion[]>([]);
  protected readonly message = signal('');
  protected readonly dateFr = dateFr;
  protected readonly euros = euros;
  protected occasionChoisie: number | null = null;
  protected annee = new Date().getFullYear();

  constructor() {
    effect(() => this.charger(+this.id()));
  }

  protected enregistrer(): void {
    const s = this.saisie()!;
    this.api
      .modifierPersonne(+this.id(), { ...s, budgetHabituel: nombre(s.budgetHabituel) })
      .subscribe({
        next: (p) => {
          this.titre.set(p.nom);
          this.message.set('Enregistré.');
        },
        error: (e) => this.message.set(messageErreur(e)),
      });
  }

  protected supprimer(): void {
    const id = +this.id();
    this.api.cadeauxDePersonne(id).subscribe(({ cadeaux }) => {
      const texte = `Supprimer ${this.titre()} et ses ${cadeaux} cadeau(x), historique compris ? C'est définitif.`;
      if (confirm(texte)) {
        this.api.supprimerPersonne(id).subscribe(() => this.router.navigate(['/personnes']));
      }
    });
  }

  protected ouvrir(): void {
    if (this.occasionChoisie == null) return;
    this.api.ouvrirCible(this.occasionChoisie, +this.id(), this.annee).subscribe({
      next: (d) => this.router.navigate(['/cibles', d.resume.id]),
      error: (e) => this.message.set(messageErreur(e)),
    });
  }

  private charger(id: number): void {
    this.api.personne(id).subscribe((p) => {
      this.titre.set(p.nom);
      this.saisie.set({ nom: p.nom, trancheAge: p.trancheAge, budgetHabituel: p.budgetHabituel, notes: p.notes });
    });
    this.api.ciblesDePersonne(id).subscribe((c) => this.cibles.set(c));
    this.api.occasions().subscribe((os) => {
      const liees = os.filter((o) => o.personnes.some((l) => l.personneId === id));
      this.occasionsLiees.set(liees);
      this.occasionChoisie = liees[0]?.id ?? null;
    });
  }
}
