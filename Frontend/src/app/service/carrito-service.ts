import { Injectable, computed, signal } from '@angular/core';

@Injectable({
  providedIn: 'root',
})
export class CarritoService {
  private readonly itemsSignal = signal<any[]>([]);

  public readonly items = this.itemsSignal.asReadonly();
  public readonly cantidadTotal = computed(() =>
    this.itemsSignal().reduce((sum, item) => sum + (item.cantidad || 0), 0)
  );
  public readonly totalCalculado = computed(() =>
    this.itemsSignal().reduce(
      (sum, item) => sum + ((Number(item.precioBase) || 0) * (item.cantidad || 0)),
      0
    )
  );

  agregar(producto: any): void {
    const salsas = this.normalizarAcompanamientos(producto.salsas || []);
    const toppings = this.normalizarAcompanamientos(producto.toppings || []);

    this.itemsSignal.update((actual) => {
      const copia = actual.map((item) => ({ ...item }));
      const index = copia.findIndex(
        (p) =>
          p.idProducto === producto.idProducto &&
          JSON.stringify(p.salsas || []) === JSON.stringify(salsas) &&
          JSON.stringify(p.toppings || []) === JSON.stringify(toppings)
      );

      if (index >= 0) {
        copia[index] = {
          ...copia[index],
          cantidad: copia[index].cantidad + 1,
        };
      } else {
        copia.push({
          ...producto,
          salsas,
          toppings,
          cantidad: 1,
        });
      }
      return copia;
    });
  }

  private normalizarAcompanamientos(arr: any[]): string[] {
    if (!arr || arr.length === 0) {
      return [];
    }

    return arr.map((item) => {
      if (typeof item === 'string') {
        return item;
      }
      return item.nombre || item.name || String(item);
    });
  }

  obtenerItems(): any[] {
    return this.itemsSignal();
  }

  aumentar(index: number): void {
    this.itemsSignal.update((actual) => {
      if (index < 0 || index >= actual.length) return actual;
      const copia = [...actual];
      copia[index] = { ...copia[index], cantidad: copia[index].cantidad + 1 };
      return copia;
    });
  }

  disminuir(index: number): void {
    this.itemsSignal.update((actual) => {
      if (index < 0 || index >= actual.length) return actual;
      if (actual[index].cantidad <= 1) return actual;
      const copia = [...actual];
      copia[index] = { ...copia[index], cantidad: copia[index].cantidad - 1 };
      return copia;
    });
  }

  eliminar(index: number): void {
    this.itemsSignal.update((actual) => {
      if (index < 0 || index >= actual.length) return actual;
      return actual.filter((_, i) => i !== index);
    });
  }

  limpiar(): void {
    this.itemsSignal.set([]);
  }

  total(): number {
    return this.totalCalculado();
  }
}
