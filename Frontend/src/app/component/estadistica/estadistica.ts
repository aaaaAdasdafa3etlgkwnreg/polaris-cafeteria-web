import { Component, OnDestroy, OnInit } from '@angular/core';
import { EstadisticaService } from '../../service/estadistica-service';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Chart, registerables } from 'chart.js';

@Component({
  selector: 'app-estadistica',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './estadistica.html',
  styleUrl: './estadistica.css',
})
export class Estadistica implements OnInit, OnDestroy {
  totalHoy: number = 0;
  productos: any[] = [];
  inicio: string = '';
  fin: string = '';
  cargando: boolean = false;

  private productoChartInstance: Chart | null = null;
  private ventasChartInstance: Chart | null = null;

  constructor(private estadisticaService: EstadisticaService) {
    Chart.register(...registerables);
  }

  ngOnInit(): void {
    const hoy = new Date();
    const hace7Dias = new Date();
    hace7Dias.setDate(hoy.getDate() - 7);

    this.inicio = hace7Dias.toISOString().substring(0, 10);
    this.fin = hoy.toISOString().substring(0, 10);

    this.buscar();
    this.cargarVentasSemana();
  }

  ngOnDestroy(): void {
    this.productoChartInstance?.destroy();
    this.ventasChartInstance?.destroy();
  }

  buscar(): void {
    if (!this.inicio || !this.fin) {
      return;
    }
    this.cargando = true;
    this.estadisticaService.productoEstrella(this.inicio, this.fin).subscribe({
      next: (res: any[]) => {
        this.cargando = false;
        const datos = Array.isArray(res) ? res : [];
        this.productos = datos;

        const labels = datos.length > 0 ? datos.map((p) => p.nombre) : ['Sin datos'];
        const cantidades = datos.length > 0 ? datos.map((p) => p.totalVendido) : [0];

        this.productoChartInstance?.destroy();
        this.productoChartInstance = new Chart('productoChart', {
          type: 'bar',
          data: {
            labels,
            datasets: [
              {
                label: 'Unidades vendidas',
                data: cantidades,
                backgroundColor: 'rgba(14, 165, 233, 0.6)',
                borderColor: 'rgba(2, 132, 199, 1)',
                borderWidth: 1,
              },
            ],
          },
          options: {
            responsive: true,
            plugins: {
              legend: { display: true },
              title: { display: true, text: 'Productos Estrella por Rango' },
            },
            scales: {
              y: { beginAtZero: true },
            },
          },
        });
      },
      error: (err) => {
        this.cargando = false;
        console.error('Error al cargar productos estrella:', err);
      },
    });
  }

  cargarVentasSemana(): void {
    this.estadisticaService.ventasSemana().subscribe({
      next: (res: any[]) => {
        const datos = Array.isArray(res) ? res : [];
        const dias = datos.length > 0 ? datos.map((d: any) => d.dia) : ['Sin datos'];
        const totales = datos.length > 0 ? datos.map((d: any) => d.total) : [0];
        this.totalHoy = datos.length > 0 ? Number(datos[datos.length - 1]?.total || 0) : 0;

        this.ventasChartInstance?.destroy();
        this.ventasChartInstance = new Chart('ventasSemanaChart', {
          type: 'bar',
          data: {
            labels: dias,
            datasets: [
              {
                label: 'Ventas por día (S/.)',
                data: totales,
                backgroundColor: 'rgba(255, 99, 132, 0.5)',
                borderColor: 'rgba(255, 99, 132, 1)',
                borderWidth: 1,
              },
            ],
          },
          options: {
            responsive: true,
            plugins: {
              legend: { display: true },
              title: { display: true, text: 'Ventas Semanales' },
            },
            scales: {
              y: { beginAtZero: true },
            },
          },
        });
      },
      error: (err) => {
        console.error('Error al cargar ventas semanales:', err);
      },
    });
  }
}
