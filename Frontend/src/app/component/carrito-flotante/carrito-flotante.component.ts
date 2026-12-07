import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router } from '@angular/router';
import { CarritoService } from '../../service/carrito-service';
import { ClienteService } from '../../service/cliente.service';
import { ModalClienteService } from '../../service/modal-cliente.service';
import { NotificationService } from '../../service/notification.service';

/**
 * Carrito Flotante reactivo mediante Angular Signals (sin polling setInterval).
 */
@Component({
  selector: 'app-carrito-flotante',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './carrito-flotante.component.html',
  styleUrl: './carrito-flotante.component.css'
})
export class CarritoFlotanteComponent {

  private carritoService = inject(CarritoService);
  readonly items = this.carritoService.items;
  readonly cantidadTotal = this.carritoService.cantidadTotal;
  readonly totalSignal = this.carritoService.totalCalculado;
  mostrarDetalle = false;

  constructor(
    private clienteService: ClienteService,
    private modalClienteService: ModalClienteService,
    private router: Router,
    private notificationService: NotificationService
  ) {}

  getCantidadTotal(): number {
    return this.cantidadTotal();
  }

  getTotal(): number {
    return this.totalSignal();
  }

  aumentar(index: number): void {
    const lista = this.items();
    if (index >= 0 && index < lista.length) {
      this.carritoService.aumentar(index);
    }
  }

  disminuir(index: number): void {
    const lista = this.items();
    if (index >= 0 && index < lista.length) {
      if (lista[index].cantidad === 1) {
        this.eliminar(index);
      } else {
        this.carritoService.disminuir(index);
      }
    }
  }

  eliminar(index: number): void {
    const lista = this.items();
    if (index >= 0 && index < lista.length) {
      const itemNombre = lista[index].nombre;
      this.carritoService.eliminar(index);
      this.notificationService.success(`${itemNombre} eliminado del carrito`);
    }
  }

  irAPedido(): void {
    if (!this.clienteService.isClienteLogueado()) {
      this.modalClienteService.abrirModal();
      this.notificationService.warning('Por favor inicia sesión para continuar');
      return;
    }

    if (this.items().length === 0) {
      this.notificationService.warning('El carrito está vacío');
      return;
    }

    setTimeout(() => {
      this.router.navigate(['/pedido']);
      this.mostrarDetalle = false;
    }, 300);
  }

  volverACategorias(): void {
    this.router.navigate(['/categoria']);
    this.mostrarDetalle = false;
  }

  toggleDetalle(): void {
    this.mostrarDetalle = !this.mostrarDetalle;
  }

  cerrarPanel(): void {
    this.mostrarDetalle = false;
  }
}
