import { Component, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Api, Cadeau, Detail, STATUTS, Statut, dateFr, euros, messageErreur, nombre } from './api';

const ORDRE: Statut[] = ['IDEE', 'A_ACHETER', 'PRET', 'OFFERT', 'ECARTE'];

@Component({
  selector: 'app-cible',
  imports: [FormsModule, RouterLink],
  template: `
    <p><a routerLink="/">← Prochaines occasions</a></p>
    @if (detail(); as d) {
      <h2>
        <a [routerLink]="['/personnes', d.resume.personneId]">{{ d.resume.personne }}</a> ·
        {{ d.resume.occasion }} {{ d.resume.annee }}
      </h2>
      <p>
        {{ dateFr(d.resume.date) }}
        @if (d.resume.joursRestants >= 0) {
          (dans {{ d.resume.joursRestants }} jour(s))
        }
        @if (!d.resume.lienActif) {
          · <em>personne retirée de cette occasion</em>
        }
      </p>
      <form class="ligne" (ngSubmit)="budget()">
        <label
          >Budget cette année (€)
          <input name="budget" type="number" min="0" step="1" [(ngModel)]="surcharge" [placeholder]="euros(d.resume.budget)"
        /></label>
        <button type="submit" class="petit">Appliquer</button>
        <small class="aide">Vide : budget de l'occasion ou budget habituel ({{ euros(d.resume.budget) }}).</small>
      </form>

      <h3>Cadeaux</h3>
      <ul class="cadeaux">
        @for (k of trier(d.cadeaux); track k.id) {
          <li [class]="'statut-' + k.statut">
            <span class="badge">{{ STATUTS[k.statut] }}</span>
            <span class="corps"
              >{{ k.libelle }} <small>{{ prixAffiche(k) }}{{ k.source === 'IA' ? ' · suggestion IA' : '' }}{{ k.categorie ? ' · ' + k.categorie : '' }}</small>
              @if (k.justification && k.statut !== 'ECARTE') {
                <small>{{ k.justification }}</small>
              }
            </span>
            <span class="actions">
              @for (s of etapes(k); track s.statut) {
                <button type="button" class="petit" [class.retour]="s.retour" (click)="passer(k, s.statut)">
                  {{ s.retour ? '←' : '→' }} {{ STATUTS[s.statut] }}
                </button>
              }
              <button type="button" class="petit danger" (click)="supprimer(k)" aria-label="Supprimer">✕</button>
            </span>
          </li>
        } @empty {
          <li class="vide">Aucun cadeau ni idée pour l'instant.</li>
        }
      </ul>

      @if (d.resume.lienActif) {
        <p>
          <button type="button" (click)="generer()" [disabled]="generation() || d.quotaIa.restantes === 0">
            {{ generation() ? 'Recherche en cours…' : 'Générer des idées' }}
          </button>
          <small class="aide" aria-live="polite">
            @if (d.quotaIa.restantes === 0) {
              Limite de {{ d.quotaIa.limite }} générations atteinte aujourd'hui, réessaie demain.
            } @else if (generation()) {
              Cela peut prendre jusqu'à une minute.
            } @else {
              3 idées selon la fiche, le budget et les cadeaux passés. Écarte celles qui ne vont pas : elles ne
              reviendront pas. Encore {{ d.quotaIa.restantes }} aujourd'hui.
            }
          </small>
        </p>
      }

      <form class="carte-form ligne" (ngSubmit)="ajouter()">
        <label>Idée <input name="libelle" [(ngModel)]="libelle" placeholder="ex. livre de jardinage" /></label>
        <label>Prix (€) <input name="prix" type="number" min="0" step="1" [(ngModel)]="prix" /></label>
        <button type="submit" [disabled]="!libelle.trim()">Ajouter</button>
      </form>
      @if (message()) {
        <p role="alert">{{ message() }}</p>
      }

      <div class="colonnes">
        <section>
          <h3>Déjà offert à {{ d.resume.personne }}</h3>
          <ul class="liste">
            @for (h of d.historique; track h.id) {
              <li>{{ h.libelle }} <small>{{ h.occasion }} {{ h.annee }}</small></li>
            } @empty {
              <li class="vide">Rien d'enregistré.</li>
            }
          </ul>
        </section>
        <section>
          <h3>Prévu pour d'autres occasions</h3>
          <ul class="liste">
            @for (h of d.engages; track h.id) {
              <li>{{ h.libelle }} <small>{{ STATUTS[h.statut] }} · {{ h.occasion }} {{ h.annee }}</small></li>
            } @empty {
              <li class="vide">Rien.</li>
            }
          </ul>
        </section>
      </div>
    }
  `,
})
export class CibleDetail {
  private readonly api = inject(Api);
  readonly id = input.required<string>();

  protected readonly detail = signal<Detail | null>(null);
  protected readonly message = signal('');
  /** Une génération est en cours : le bouton est bloqué, un double clic coûterait deux appels. */
  protected readonly generation = signal(false);
  protected readonly STATUTS = STATUTS;
  protected readonly dateFr = dateFr;
  protected readonly euros = euros;
  protected libelle = '';
  protected prix: number | string | null = null;
  protected surcharge: number | string | null = null;

  constructor() {
    effect(() => this.charger(+this.id()));
  }

  /** Étapes possibles, l'avancée d'abord ; un retour d'un cran est marqué « ← » (D14). */
  protected etapes(k: Cadeau): { statut: Statut; retour: boolean }[] {
    const rang = (s: Statut) => (s === 'ECARTE' ? 0.5 : ORDRE.indexOf(s));
    return k.suivants
      .map((statut) => ({ statut, retour: rang(statut) < rang(k.statut) }))
      .sort(
        (a, b) =>
          Number(a.retour) - Number(b.retour) ||
          Number(a.statut === 'ECARTE') - Number(b.statut === 'ECARTE') ||
          rang(a.statut) - rang(b.statut),
      );
  }

  protected trier(cadeaux: Cadeau[]): Cadeau[] {
    return [...cadeaux].sort((a, b) => ORDRE.indexOf(b.statut) - ORDRE.indexOf(a.statut) || a.id - b.id);
  }

  protected ajouter(): void {
    this.api.ajouterCadeau(+this.id(), this.libelle, nombre(this.prix)).subscribe({
      next: () => {
        this.libelle = '';
        this.prix = null;
        this.charger(+this.id());
      },
      error: (e) => this.message.set(messageErreur(e)),
    });
  }

  /** Prix saisi, sinon fourchette estimée par l'IA. */
  protected prixAffiche(k: Cadeau): string {
    return k.prix == null && k.prixMax != null ? `${euros(k.prixMin)} à ${euros(k.prixMax)}` : euros(k.prix);
  }

  protected generer(): void {
    const id = +this.id();
    this.message.set('');
    this.generation.set(true);
    this.api.suggerer(id).subscribe({
      next: (d) => {
        this.generation.set(false);
        // L'utilisateur a pu ouvrir une autre cible pendant l'appel.
        if (id === +this.id()) this.afficher(d);
      },
      error: (e) => {
        this.generation.set(false);
        if (id !== +this.id()) return;
        this.message.set(messageErreur(e));
        // Un échec consomme aussi le quota : relire l'état, sans effacer le message.
        this.api.cible(id).subscribe((d) => this.afficher(d));
      },
    });
  }

  protected passer(k: Cadeau, s: Statut): void {
    this.api.statut(k.id, s).subscribe({
      next: () => this.charger(+this.id()),
      error: (e) => this.message.set(messageErreur(e)),
    });
  }

  protected supprimer(k: Cadeau): void {
    if (confirm(`Supprimer « ${k.libelle} » ?`)) {
      this.api.supprimerCadeau(k.id).subscribe(() => this.charger(+this.id()));
    }
  }

  protected budget(): void {
    this.api.budgetCible(+this.id(), nombre(this.surcharge)).subscribe({
      next: (d) => this.afficher(d),
      error: (e) => this.message.set(messageErreur(e)),
    });
  }

  private charger(id: number): void {
    this.message.set('');
    this.api.cible(id).subscribe((d) => this.afficher(d));
  }

  private afficher(d: Detail): void {
    this.detail.set(d);
    this.surcharge = d.budgetSurcharge;
  }
}
