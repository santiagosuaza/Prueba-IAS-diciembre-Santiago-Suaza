// Medición de rendimiento (RNF-01 / RNF-02, ADR-014). Node 18+ sin dependencias: usa fetch nativo.
//
// Tasa de llegada constante: cada 1000/RPS ms se lanza una petición SIN esperar a la anterior, así una respuesta
// lenta no frena el ritmo (modelo "open", igual que el constant-arrival-rate de k6).
//
// Uso (desde la raíz del repositorio, con la app arriba):
//   $env:TOKEN = (cd prueba; .\gradlew.bat -q generarToken --args="l.rendon AG-12 ANALISTA")
//   node carga/radicar-8rps.mjs                                  # POST a 8/s durante 60 s, umbral p95 300 ms
//   $env:MODO="get"; $env:ID="SOL-26-003989"; node carga/radicar-8rps.mjs   # GET, umbral p95 150 ms
//
// Variables: TOKEN (obligatoria), URL (http://localhost:8080), RPS (8), SEGUNDOS (60), MODO (post|get), ID.
// Sale con código 1 si el p95 supera el umbral o si alguna respuesta no es la esperada (201 en POST, 200 en GET).

const TOKEN = process.env.TOKEN;
const URL_BASE = process.env.URL ?? 'http://localhost:8080';
const RPS = Number(process.env.RPS ?? 8);
const SEGUNDOS = Number(process.env.SEGUNDOS ?? 60);
const MODO = (process.env.MODO ?? 'post').toLowerCase();
const ID = process.env.ID ?? 'SOL-26-003989';
const UMBRAL_MS = MODO === 'get' ? 150 : 300;
const ESPERADO = MODO === 'get' ? 200 : 201;

if (!TOKEN) {
  console.error('Falta la variable TOKEN (genérala con la tarea Gradle generarToken).');
  process.exit(2);
}

// Prefijo distinto por corrida: cada POST da de alta un asociado nuevo (el caso más costoso: dos consecutivos,
// un INSERT de asociado y uno de solicitud). Los datos son ficticios.
const corrida = String(Date.now() % 1_000_000).padStart(6, '0');

function cuerpoRadicacion(i) {
  return JSON.stringify({
    asociado: {
      tipo_documento: 'CC',
      documento: `9${corrida}${String(i).padStart(4, '0')}`,
      nombres: 'Asociado Prueba Carga',
      celular: '3000000000',
      correo: 'carga@ejemplo.co',
      pagadora_id: 'PAG-02',
      fecha_ingreso: '2020-01-15',
      tipo_contrato: 'INDEFINIDO',
      salario_neto: 4200000,
      descuentos_vigentes: 950000,
    },
    monto: 20000000,
    plazo_meses: 36,
  });
}

function peticion(i) {
  const cabeceras = { Authorization: `Bearer ${TOKEN}` };
  if (MODO === 'get') {
    return fetch(`${URL_BASE}/solicitudes/${ID}`, { headers: cabeceras });
  }
  return fetch(`${URL_BASE}/solicitudes`, {
    method: 'POST',
    headers: { ...cabeceras, 'Content-Type': 'application/json' },
    body: cuerpoRadicacion(i),
  });
}

const resultados = [];

async function medir(i) {
  const inicio = performance.now();
  try {
    const respuesta = await peticion(i);
    await respuesta.arrayBuffer(); // el tiempo incluye leer el cuerpo completo
    resultados.push({ ms: performance.now() - inicio, estado: respuesta.status });
  } catch (error) {
    resultados.push({ ms: performance.now() - inicio, estado: 'ERROR' });
  }
}

function percentil(ordenados, p) {
  const indice = Math.min(ordenados.length - 1, Math.ceil((p / 100) * ordenados.length) - 1);
  return ordenados[Math.max(0, indice)];
}

const total = RPS * SEGUNDOS;
const intervaloMs = 1000 / RPS;
const pendientes = [];
const inicioPrueba = performance.now();

console.log(`${MODO.toUpperCase()} ${URL_BASE} · ${RPS}/s durante ${SEGUNDOS} s (${total} peticiones) · umbral p95 < ${UMBRAL_MS} ms`);

await new Promise((resolver) => {
  let lanzadas = 0;
  const reloj = setInterval(() => {
    pendientes.push(medir(lanzadas));
    lanzadas += 1;
    if (lanzadas >= total) {
      clearInterval(reloj);
      resolver();
    }
  }, intervaloMs);
});
await Promise.all(pendientes);

const duracionS = (performance.now() - inicioPrueba) / 1000;
const tiempos = resultados.map((r) => r.ms).sort((a, b) => a - b);
const porEstado = resultados.reduce((acc, r) => ({ ...acc, [r.estado]: (acc[r.estado] ?? 0) + 1 }), {});
const correctas = porEstado[ESPERADO] ?? 0;
const p95 = percentil(tiempos, 95);
const fmt = (ms) => `${ms.toFixed(1)} ms`;

console.log(`fecha            ${new Date().toISOString()}`);
console.log(`duración         ${duracionS.toFixed(1)} s · tasa real ${(resultados.length / duracionS).toFixed(2)}/s`);
console.log(`respuestas       ${JSON.stringify(porEstado)} · ${((100 * correctas) / resultados.length).toFixed(1)} % con ${ESPERADO}`);
console.log(`latencia         p50 ${fmt(percentil(tiempos, 50))} · p95 ${fmt(p95)} · p99 ${fmt(percentil(tiempos, 99))} · máx ${fmt(tiempos.at(-1))}`);

const cumple = p95 < UMBRAL_MS && correctas === resultados.length;
console.log(cumple ? `RESULTADO        CUMPLE (p95 < ${UMBRAL_MS} ms y 100 % ${ESPERADO})` : 'RESULTADO        NO CUMPLE');
process.exit(cumple ? 0 : 1);
