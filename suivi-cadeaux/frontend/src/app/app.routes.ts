import { Routes } from '@angular/router';
import { CibleDetail } from './cible';
import { OccasionDetail } from './occasion';
import { Occasions } from './occasions';
import { PersonneDetail } from './personne';
import { Personnes } from './personnes';
import { Prochaines } from './prochaines';

export const routes: Routes = [
  { path: '', component: Prochaines, title: 'Suivi cadeaux' },
  { path: 'personnes', component: Personnes, title: 'Personnes' },
  { path: 'personnes/:id', component: PersonneDetail, title: 'Personne' },
  { path: 'occasions', component: Occasions, title: 'Occasions' },
  { path: 'occasions/:id', component: OccasionDetail, title: 'Occasion' },
  { path: 'cibles/:id', component: CibleDetail, title: 'Cadeaux' },
  { path: '**', redirectTo: '' },
];
