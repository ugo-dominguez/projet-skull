import { errorMessage } from '../core/http.js';
import { getUser } from '../models/SessionModel.js';
import { SkinsModel } from '../models/SkinsModel.js';
import { MarketplaceView } from '../views/MarketplaceView.js';
import { handleAuthError, requireAuth } from './AuthGuard.js';

export class MarketplaceController {
  constructor() {
    this.skins = new SkinsModel();
    this.view = new MarketplaceView();
  }

  async init() {
    if (!requireAuth()) return;
    this.view.bindRefresh(() => this.refresh());
    if (getUser().admin) this.view.enableAdminForm((data) => this.createSkin(data));
    await this.refresh();
  }

  async refresh() {
    this.view.hideMessage();
    try {
      const catalog = await this.skins.fetchCatalog();
      this.view.renderSkins(catalog, {
        onBuy: (skin) => this.requestChallenge(skin),
        onEquip: (skin) => this.equip(skin),
      });
    } catch (err) {
      if (!handleAuthError(err)) this.view.showMessage(errorMessage(err, 'Impossible de charger la marketplace.'));
    }
  }

  async requestChallenge(skin) {
    try {
      const challenge = await this.skins.requestChallenge(skin.id);
      this.view.showChallenge(skin.id, challenge, (answer) => this.purchase(skin, challenge, answer));
      return true;
    } catch (err) {
      if (!handleAuthError(err)) this.view.showMessage(errorMessage(err, "Impossible d'obtenir un calcul."));
      return false;
    }
  }

  async purchase(skin, challenge, answer) {
    if (Number.isNaN(answer)) { this.view.showMessage('Entrez un nombre.'); return false; }
    try {
      await this.skins.purchase(skin.id, challenge.challengeId, answer);
      this.view.showMessage(`Bonne réponse ! L'apparence ${skin.name} est débloquée pour tous les joueurs.`, 'success');
      await this.refresh();
    } catch (err) {
      if (handleAuthError(err)) return true;
      this.view.showMessage(errorMessage(err, 'Achat impossible.') + ' Cliquez sur « Acheter » pour un nouveau calcul.');
      this.view.resetChallenge(skin.id);
    }
    return true;
  }

  async equip(skin) {
    try {
      await this.skins.equip(skin.id);
      this.view.showMessage(`Apparence ${skin.name} équipée.`, 'success');
      await this.refresh();
      return true;
    } catch (err) {
      if (!handleAuthError(err)) this.view.showMessage(errorMessage(err, "Impossible d'équiper cette apparence."));
      return false;
    }
  }

  async createSkin(data) {
    try {
      await this.skins.create(data);
      this.view.showMessage(`Apparence ${data.name} créée.`, 'success');
      this.view.resetCreateForm();
      await this.refresh();
    } catch (err) {
      if (!handleAuthError(err)) this.view.showMessage(errorMessage(err, "Impossible de créer l'apparence."));
    }
  }
}
