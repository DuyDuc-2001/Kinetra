// Serialized transaction double. Real Firestore emulator and deployed checks remain necessary.
export class MemoryStore {
  records = new Map(); queue = Promise.resolve();
  collection(name) { return new Query(this, name); }
  async runTransaction(work) {
    const previous = this.queue; let release;
    this.queue = new Promise(resolve => { release = resolve; }); await previous;
    const writes = [];
    try {
      const result = await work({ get: async ref => { if (writes.length) throw new Error('Read after write'); return ref.get(); },
        set: (ref, data, options) => writes.push(() => ref.apply(data, options)),
        update: (ref, data) => writes.push(() => ref.apply(data, { merge: true })),
        delete: ref => writes.push(() => this.records.delete(ref.path)) });
      writes.forEach(fn => fn()); return result;
    } finally { release(); }
  }
}
class Ref {
  constructor(store, path) { Object.assign(this, { store, path, id: path.split('/').at(-1) }); }
  async get() { const data = this.store.records.get(this.path); return { id: this.id, ref: this, exists: data !== undefined, data: () => data === undefined ? undefined : structuredClone(data) }; }
  apply(data, options = {}) { this.store.records.set(this.path, { ...(options.merge ? this.store.records.get(this.path) : {}), ...structuredClone(data) }); }
  async set(data, options) { this.apply(data, options); }
  async delete() { this.store.records.delete(this.path); }
}
class Query {
  constructor(store, name, filters = [], count = Infinity, after = '') { Object.assign(this, { store, name, filters, count, after }); }
  doc(id) { if (!id || id.includes('/')) throw new Error('Invalid id'); return new Ref(this.store, `${this.name}/${id}`); }
  where(key, op, value) { if (!['==','<='].includes(op)) throw new Error('Unsupported operator'); return new Query(this.store, this.name, [...this.filters, [key, value, op]], this.count, this.after); }
  orderBy() { return this; }
  limit(count) { return new Query(this.store, this.name, this.filters, count, this.after); }
  startAfter(snapshot) { return new Query(this.store, this.name, this.filters, this.count, snapshot.id); }
  async get() {
    const docs = [];
    for (const path of [...this.store.records.keys()].sort()) {
      if (!path.startsWith(`${this.name}/`) || path.slice(this.name.length + 1).includes('/')) continue;
      const ref = new Ref(this.store, path), data = this.store.records.get(path);
      if (ref.id > this.after && this.filters.every(([key, value, op]) => op === '<=' ? data[key] <= value : data[key] === value)) docs.push(await ref.get());
      if (docs.length >= this.count) break;
    }
    return { docs, size: docs.length, empty: !docs.length };
  }
}
