import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

export type Statut = 'IDEE' | 'A_ACHETER' | 'PRET' | 'OFFERT' | 'ECARTE';
export type TypeOccasion = 'ANNIVERSAIRE' | 'NOEL' | 'SAINT_VALENTIN' | 'PERSONNALISEE';
export type Recurrence = 'ANNUELLE' | 'UNIQUE';

export const STATUTS: Record<Statut, string> = {
  IDEE: 'Idée',
  A_ACHETER: 'À acheter',
  PRET: 'Prêt',
  OFFERT: 'Offert',
  ECARTE: 'Écarté',
};

export const TYPES: Record<TypeOccasion, string> = {
  ANNIVERSAIRE: 'Anniversaire',
  NOEL: 'Noël',
  SAINT_VALENTIN: 'Saint-Valentin',
  PERSONNALISEE: 'Personnalisée',
};

export interface Personne {
  id: number;
  nom: string;
  trancheAge: string | null;
  budgetHabituel: number | null;
  notes: string;
}

export interface Lien {
  personneId: number;
  nom: string;
  budget: number | null;
  actif: boolean;
}

export interface Occasion {
  id: number;
  libelle: string;
  type: TypeOccasion;
  dateReference: string;
  recurrence: Recurrence;
  personnes: Lien[];
}

export interface Resume {
  id: number;
  annee: number;
  date: string;
  joursRestants: number;
  occasionId: number;
  occasion: string;
  type: TypeOccasion;
  personneId: number;
  personne: string;
  lienActif: boolean;
  budget: number | null;
  idees: number;
  engages: number;
  offerts: number;
  aPreparer: boolean;
}

export interface Cadeau {
  id: number;
  cibleId: number;
  libelle: string;
  prix: number | null;
  statut: Statut;
  suivants: Statut[];
  source: 'MOI' | 'IA';
  justification: string | null;
  categorie: string | null;
  prixMin: number | null;
  prixMax: number | null;
}

export interface CadeauAilleurs {
  id: number;
  libelle: string;
  prix: number | null;
  statut: Statut;
  occasion: string;
  annee: number;
  date: string;
}

export interface Detail {
  resume: Resume;
  budgetSurcharge: number | null;
  cadeaux: Cadeau[];
  historique: CadeauAilleurs[];
  engages: CadeauAilleurs[];
  quotaIa: { limite: number; restantes: number };
}

export type SaisiePersonne = Omit<Personne, 'id'>;
export interface SaisieOccasion {
  libelle: string;
  type: TypeOccasion;
  dateReference: string;
  recurrence: Recurrence;
}

/** Appels à l'API du domaine. Le jeton CSRF est ajouté par HttpClient (cookie XSRF-TOKEN). */
@Injectable({ providedIn: 'root' })
export class Api {
  private readonly http = inject(HttpClient);

  prochaines(jours: number) {
    return this.http.get<Resume[]>(`/api/prochaines?jours=${jours}`);
  }

  personnes() {
    return this.http.get<Personne[]>('/api/personnes');
  }
  personne(id: number) {
    return this.http.get<Personne>(`/api/personnes/${id}`);
  }
  creerPersonne(s: SaisiePersonne) {
    return this.http.post<Personne>('/api/personnes', s);
  }
  modifierPersonne(id: number, s: SaisiePersonne) {
    return this.http.put<Personne>(`/api/personnes/${id}`, s);
  }
  cadeauxDePersonne(id: number) {
    return this.http.get<{ cadeaux: number }>(`/api/personnes/${id}/suppression`);
  }
  supprimerPersonne(id: number) {
    return this.http.delete<{ cadeauxSupprimes: number }>(`/api/personnes/${id}`);
  }
  ciblesDePersonne(id: number) {
    return this.http.get<Resume[]>(`/api/personnes/${id}/cibles`);
  }

  occasions() {
    return this.http.get<Occasion[]>('/api/occasions');
  }
  occasion(id: number) {
    return this.http.get<Occasion>(`/api/occasions/${id}`);
  }
  creerOccasion(s: SaisieOccasion) {
    return this.http.post<Occasion>('/api/occasions', s);
  }
  modifierOccasion(id: number, s: SaisieOccasion) {
    return this.http.put<Occasion>(`/api/occasions/${id}`, s);
  }
  cadeauxDOccasion(id: number) {
    return this.http.get<{ cadeaux: number }>(`/api/occasions/${id}/suppression`);
  }
  supprimerOccasion(id: number) {
    return this.http.delete<{ cadeauxSupprimes: number }>(`/api/occasions/${id}`);
  }
  lier(occasionId: number, personneId: number, budget: number | null) {
    return this.http.post<Occasion>(`/api/occasions/${occasionId}/personnes`, { personneId, budget });
  }
  retirer(occasionId: number, personneId: number) {
    return this.http.delete<Occasion>(`/api/occasions/${occasionId}/personnes/${personneId}`);
  }

  ouvrirCible(occasionId: number, personneId: number, annee: number) {
    return this.http.post<Detail>('/api/cibles', { occasionId, personneId, annee });
  }
  cible(id: number) {
    return this.http.get<Detail>(`/api/cibles/${id}`);
  }
  budgetCible(id: number, budget: number | null) {
    return this.http.put<Detail>(`/api/cibles/${id}/budget`, { budget });
  }
  ajouterCadeau(cibleId: number, libelle: string, prix: number | null) {
    return this.http.post<Cadeau>(`/api/cibles/${cibleId}/cadeaux`, { libelle, prix });
  }
  suggerer(cibleId: number) {
    return this.http.post<Detail>(`/api/cibles/${cibleId}/suggestions`, null);
  }
  modifierCadeau(id: number, libelle: string, prix: number | null) {
    return this.http.put<Cadeau>(`/api/cadeaux/${id}`, { libelle, prix });
  }
  statut(id: number, statut: Statut) {
    return this.http.post<Cadeau>(`/api/cadeaux/${id}/statut`, { statut });
  }
  supprimerCadeau(id: number) {
    return this.http.delete<void>(`/api/cadeaux/${id}`);
  }
}

/** Message lisible d'une erreur d'API (le corps porte « detail » ou « message »). */
export function messageErreur(e: unknown): string {
  const corps = (e as { error?: { detail?: string; message?: string } })?.error;
  return corps?.detail || corps?.message || "L'opération a échoué.";
}

export function euros(v: number | null | undefined): string {
  return v == null ? '—' : `${v.toLocaleString('fr-FR', { maximumFractionDigits: 2 })} €`;
}

export function dateFr(iso: string): string {
  return new Date(iso + 'T12:00:00').toLocaleDateString('fr-FR', {
    weekday: 'short',
    day: 'numeric',
    month: 'long',
    year: 'numeric',
  });
}

/** Convertit un champ de saisie numérique (chaîne vide → null). */
export function nombre(v: unknown): number | null {
  if (v === null || v === undefined || v === '') return null;
  const n = Number(v);
  return Number.isFinite(n) ? n : null;
}
