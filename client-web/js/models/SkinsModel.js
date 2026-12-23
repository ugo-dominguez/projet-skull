import { apiRequest } from '../core/http.js';

export class SkinsModel {
  constructor() {
    this.owned = [];
  }

  async loadOwned() {
    this.owned = await apiRequest(CONFIG.MARKET_SERVICE_URL, '/me/skins');
    return this.owned;
  }

  async loadAll() {
    const list = await apiRequest(CONFIG.MARKET_SERVICE_URL, '/skins');
    const byId = {};
    list.forEach((s) => { byId[s.id] = s; });
    return byId;
  }

  pickSkinId(choice) {
    if (choice === 'random') {
      return this.owned.length
        ? this.owned[Math.floor(Math.random() * this.owned.length)].skinId
        : null;
    }
    return choice || null;
  }

  async fetchCatalog() {
    const [skins, mine] = await Promise.all([
      apiRequest(CONFIG.MARKET_SERVICE_URL, '/skins'),
      apiRequest(CONFIG.MARKET_SERVICE_URL, '/me/skins'),
    ]);
    skins.sort((a, b) => Number(b.unlocked) - Number(a.unlocked) || a.name.localeCompare(b.name));
    const equipped = mine.find((s) => s.equipped);
    return { skins, equippedId: equipped ? equipped.skinId : undefined };
  }

  requestChallenge(skinId) {
    return apiRequest(CONFIG.MARKET_SERVICE_URL, `/skins/${skinId}/challenge`, { method: 'POST' });
  }

  purchase(skinId, challengeId, answer) {
    return apiRequest(CONFIG.MARKET_SERVICE_URL, `/skins/${skinId}/purchase`, {
      method: 'POST',
      body: JSON.stringify({ challengeId, answer }),
    });
  }

  equip(skinId) {
    return apiRequest(CONFIG.MARKET_SERVICE_URL, `/me/skins/${skinId}/equip`, { method: 'PUT' });
  }

  create(skin) {
    return apiRequest(CONFIG.MARKET_SERVICE_URL, '/skins', { method: 'POST', body: JSON.stringify(skin) });
  }
}
