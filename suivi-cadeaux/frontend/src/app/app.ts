import { Component, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';

interface Moi {
  id: number;
  email: string;
  nomAffiche: string;
  operateur: boolean;
}

type Etat = 'chargement' | 'anonyme' | 'connecte';

// T1 (lien magique) : l'API répond 401 sans session ; le front affiche alors le formulaire de
// demande de lien. La connexion elle-même se fait sur la page de confirmation servie par
// l'API (/login/ott), qui renvoie ici une fois la session ouverte.
@Component({
  selector: 'app-root',
  template: `
    <h1>Suivi cadeaux</h1>

    @switch (etat()) {
      @case ('chargement') {
        <p>Chargement…</p>
      }
      @case ('connecte') {
        <p>Bonjour {{ moi()?.nomAffiche }}.</p>
        <button type="button" (click)="deconnecter()">Se déconnecter</button>
      }
      @case ('anonyme') {
        @if (lienInvalide) {
          <p role="alert">
            Ce lien n'est plus valable (il dure 15 minutes et ne sert qu'une fois). Demande-en un
            nouveau ci-dessous.
          </p>
        }
        <form (submit)="demander($event)">
          <label for="email">Ton adresse email</label>
          <input
            id="email"
            name="email"
            type="email"
            autocomplete="email"
            required
            [value]="email()"
            (input)="email.set($any($event.target).value)"
          />
          <button type="submit" [disabled]="envoi()">Recevoir un lien de connexion</button>
        </form>
        @if (message()) {
          <p role="status">{{ message() }}</p>
        }
      }
    }
  `,
})
export class App {
  private readonly http = inject(HttpClient);

  protected readonly etat = signal<Etat>('chargement');
  protected readonly moi = signal<Moi | null>(null);
  protected readonly email = signal('');
  protected readonly envoi = signal(false);
  protected readonly message = signal('');
  protected readonly lienInvalide = new URLSearchParams(location.search).get('lien') === 'invalide';

  constructor() {
    this.http.get<Moi>('/api/moi').subscribe({
      next: (moi) => {
        this.moi.set(moi);
        this.etat.set('connecte');
      },
      // 401 : pas de session. Toute autre erreur laisse aussi le formulaire accessible.
      error: () => this.etat.set('anonyme'),
    });
  }

  protected demander(evenement: Event): void {
    evenement.preventDefault();
    this.envoi.set(true);
    this.message.set('');
    this.http
      .post<{ message: string }>('/api/auth/lien-magique', { email: this.email() })
      .subscribe({
        next: (reponse) => {
          this.message.set(reponse.message);
          this.envoi.set(false);
        },
        error: () => {
          this.message.set("L'envoi a échoué. Réessaie dans un instant.");
          this.envoi.set(false);
        },
      });
  }

  protected deconnecter(): void {
    this.http.post('/api/auth/deconnexion', null).subscribe({
      next: () => {
        this.moi.set(null);
        this.etat.set('anonyme');
      },
    });
  }
}
