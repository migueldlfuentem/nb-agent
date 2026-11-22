# Ejercicio 3: experimentación con los grados de concesión

## Enunciado

> *Manual NB3, sección 5: Exercises, Exercise 3*
>
> Again, make sure that you have a copy of the `commodityMarket.agent` package. You can continue to work
> with the copy of the previous exercise, or make yet another copy. Now, in the constructor of your
> `MyNegotiator` class add the following line:
>
> ```java
> this.nb3Algorithm.setConcessionDegrees(2, 4);
> ```
>
> With this line you can set the concession degrees discussed in Section 2.4. Replace the values 2 and 4
> by anything you like. **Experiment with this: run several negotiations sessions with different values
> and see if you get better results with different values.** You can for example run 5 different agents
> in each session with five different settings for these values and repeat this a number of times.
>
> In order to obtain enough data you may want to put the code of `RunMarketAndFiveAgents` that runs a
> negotiation session in a loop so you can run the same instance many times with different values and
> compare the results.

Como en los ejercicios anteriores, se mantienen en inglés los nombres de las materias primas.

## 1. Los grados de concesión

Según la sección 2.4.1 del manual, el agente decide qué proponer y qué aceptar comparando cada plan con
dos niveles de aspiración que dependen del tiempo:

$$m^{\alpha}_{\alpha}(t) = 1 - \frac{e^{-a_1 t/t_{dead}} - 1}{e^{-a_1} - 1} \qquad\qquad m^{\alpha}_{\beta}(t) = \frac{e^{-a_2 t/t_{dead}} - 1}{e^{-a_2} - 1}$$

- **a1** controla la aspiración propia $m^{\alpha}_{\alpha}$, que baja de 1 a 0. Cuanto mayor es a1, antes
  rebaja el agente lo que exige para sí, es decir, antes deja de buscar y se conforma.
- **a2** controla la aspiración del oponente $m^{\alpha}_{\beta}$, que sube de 0 a 1. Cuanto mayor es a2,
  antes ofrece el agente acuerdos generosos para el oponente.

La sección 2.4.2 del manual define cuatro estrategias combinando valores altos y bajos:

| Estrategia | a1 | a2 | Comportamiento esperado según el manual |
|---|---|---|---|
| **Greedy** | bajo | bajo | Solo propone planes muy egoístas; prefiere seguir buscando antes que ceder |
| **Lazy** | alto | bajo | Propone planes egoístas, pero si no los encuentra se conforma con menos antes que seguir buscando |
| **Picky** | bajo | alto | Ofrece planes generosos, pero solo si también son buenos para él; busca mucho |
| **Desperate** | alto | alto | Cede rápido aunque obtenga poca utilidad |

## 2. Implementación

### 2.1 Nueva copia del paquete

El enunciado permite seguir con la copia del ejercicio anterior o hacer otra. Se ha creado una **nueva
copia**, [`commodityMarket.myagent3`](../../src/commodityMarket/myagent3/), a partir de la del ejercicio 2,
de modo que conserva la cota superior mejorada. Los paquetes `agent` y `myagent` no se han modificado.

| Clase | Cambios respecto a `myagent` |
|---|---|
| `CmAction`, `CmWorldState`, `CmNB3Algorithm` | Ninguno (solo el `package`) |
| `MyNegotiator` | Nuevo constructor que recibe los grados de concesión (a1, a2) y los aplica |
| `RunMarketAndFiveAgents` | Permite asignar unos grados de concesión distintos a cada uno de los 5 agentes |

### 2.2 Cuidado con el orden de los parámetros

Al revisar la librería se comprobó que `setConcessionDegrees` **no recibe los parámetros en el orden
(a1, a2)**, sino al revés:

```java
// NB3Algorithm (librería NB3-1.5.jar)
public void setConcessionDegrees(double x, double y) {
    this.opp_concession_degree = x;   // el primero es a2 (oponente)
    this.my_concession_degree  = y;   // el segundo es a1 (propio)
}
// Valores por defecto: my_concession_degree = 2.0, opp_concession_degree = 4.0
```

La línea que propone el enunciado, `setConcessionDegrees(2, 4)`, no deja los valores por defecto: los
invierte (a1 = 4, a2 = 2). Por eso `MyNegotiator` recibe los grados en el orden del manual y los pasa a la
librería en el orden correcto:

```java
public MyNegotiator(String name, InetAddress serverAddress, int serverPort, double a1, double a2){
    this.myName = name;
    this.negoClient = new NegotiationClient(serverAddress, serverPort);
    this.nb3Algorithm = new CmNB3Algorithm(this);

    // setConcessionDegrees(x, y) asigna x al OPONENTE e y a uno MISMO: se pasan como (a2, a1).
    this.a1 = a1;
    this.a2 = a2;
    this.nb3Algorithm.setConcessionDegrees(a2, a1);
}
```

Se verificó con los `<Agente>_nego.log`, que registran los dos niveles de aspiración en cada decisión.
En una sesión de prueba, en t = 20 % de la sesión, los valores medidos coinciden con las fórmulas:

| Agente | a1 | a2 | $m^{\alpha}_{\alpha}$ medido / teórico | $m^{\alpha}_{\beta}$ medido / teórico |
|---|---|---|---|---|
| Alice | 8 | 1 | 0,205 / 0,202 | 0,288 / 0,287 |
| Bob | 1 | 8 | 0,712 / 0,713 | 0,795 / 0,798 |
| Charles | 2 | 4 | 0,620 / 0,619 | 0,559 / 0,561 |

## 3. Diseño del experimento

Se ha seguido la sugerencia del enunciado: **5 agentes con 5 configuraciones distintas en cada sesión**.
Se usan las cuatro estrategias del manual, con "bajo" = 1 y "alto" = 8, más la configuración por defecto
como referencia:

| Estrategia | a1 | a2 |
|---|---|---|
| Greedy | 1 | 1 |
| Lazy | 8 | 1 |
| Picky | 1 | 8 |
| Desperate | 8 | 8 |
| Default | 2 | 4 |

- Se generaron **5 instancias aleatorias** del mercado, guardadas en [`instancias/`](instancias/).
- Cada instancia se negoció **5 veces** (rotaciones). En cada rotación las estrategias se desplazan un
  agente: en la rotación r, el agente i usa la estrategia (i + r) mod 5. Así, en cada instancia, cada
  estrategia la usa una vez cada agente.
- En total, **25 sesiones de 30 s**, en las mismas condiciones que los ejercicios 1 y 2 (CPU completa y
  logs de agente activados).

El Notario asigna los nombres por orden de conexión, que cambia en cada sesión, así que el **puesto
económico** (los activos y requisitos) que le toca a cada estrategia es aleatorio. La rotación garantiza
que en cada sesión estén las cinco estrategias, y el azar reparte los puestos entre ellas.

En [`logs/`](logs/) están, para cada sesión, el `server.log`, el `console.log` (con la tabla de utilidades
y los grados de cada agente) y los `<Agente>_nego.log`. Los mensajes se han contado con el mismo criterio
que en el ejercicio 1.

## 4. Resultados

Esta sección presenta los datos de las 25 sesiones; sus causas se analizan en la
[sección 5](#5-interpretación).

### 4.1 Resultados por estrategia

La siguiente tabla agrega, para cada estrategia, sus 25 participaciones (una por sesión):

| Estrategia | Ganancia total | Ganancia media por sesión | Sesiones con ganancia | Propuestas | ACCEPT enviados | Acuerdos | Rango medio |
|---|---|---|---|---|---|---|---|
| **Greedy** (1, 1) | **125** | **5,00** | 7 | 260 | 3 | 7 | **2,75** |
| Lazy (8, 1) | 65 | 2,60 | 6 | 201 | 92 | 8 | 3,06 |
| Default (2, 4) | 62 | 2,48 | 7 | 90 | 15 | 7 | 3,00 |
| Desperate (8, 8) | 59 | 2,36 | **9** | 218 | 13 | **12** | 2,78 |
| Picky (1, 8) | 27 | 1,08 | 4 | 38 | 9 | 4 | 3,41 |

El *rango medio* es la posición media de la estrategia dentro de cada sesión, ordenando por ganancia (1 =
la que más gana, 5 = la que menos, con empates promediados). Se calcula sobre las 16 sesiones en las que
alguien ganó algo.

Greedy obtiene claramente la mayor ganancia: el doble que las siguientes. Desperate es la que participa en
más acuerdos y la que gana algo en más sesiones, pero poco cada vez. Picky es la peor en todas las
métricas: hace muy pocas propuestas y apenas cierra acuerdos. Lazy destaca por la cantidad de aceptaciones
que envía (92).

### 4.2 Ganancia por instancia

La siguiente tabla muestra la ganancia de cada estrategia sumando sus 5 rotaciones en cada instancia:

| Inst. | Greedy | Lazy | Picky | Desperate | Default | Total |
|---|---|---|---|---|---|---|
| 1 | 12 | 0 | **18** | 17 | 17 | 64 |
| 2 | 3 | **4** | 0 | 3 | 0 | 10 |
| 3 | **81** | 44 | 5 | 30 | 41 | 201 |
| 4 | 0 | 0 | 0 | 0 | 0 | 0 |
| 5 | **29** | 17 | 4 | 9 | 4 | 63 |
| **Total** | **125** | **65** | **27** | **59** | **62** | **338** |

Las instancias son muy desiguales. La 3 concentra el 59 % de toda la ganancia, y en la 4 no hubo ni una
propuesta en las 5 rotaciones. Greedy gana en 2 de las 4 instancias con actividad, y su ventaja no depende
solo de la instancia 3: sin ella, Greedy sumaría 44, seguida de Desperate (29), Picky (22), Lazy (21) y
Default (21).

### 4.3 Papel en los acuerdos: proponer o aceptar

La siguiente tabla separa, para cada estrategia, las sesiones en las que cerró acuerdos como proponente y
como aceptante, con la ganancia obtenida en cada papel:

| Estrategia | Como proponente: sesiones | Ganancia media | Como aceptante: sesiones | Ganancia media |
|---|---|---|---|---|
| Greedy | **6** | **20,0** | 1 | 5,0 |
| Lazy | 3 | 15,3 | 3 | 6,3 |
| Picky | 2 | 9,0 | 2 | 4,5 |
| Desperate | 3 | 13,7 | **7** | 2,6 |
| Default | 3 | 15,7 | 4 | 3,8 |
| **Todas** | **17** | **16,0** | **17** | **3,9** |

Proponer es mucho más rentable que aceptar: de media, +16,0 frente a +3,9, como ya se vio en el ejercicio 1.
Greedy es la estrategia que más acuerdos propone y la que más gana proponiendo. Desperate es, con
diferencia, la que más acepta, y la que menos gana cuando acepta.

### 4.4 Acuerdos confirmados

La siguiente tabla detalla los 19 acuerdos (en dos sesiones hubo dos acuerdos entre la misma pareja), con
la estrategia de cada participante:

| Sesión | Acuerdo | Proponente (estrategia) | Aceptante (estrategia) | Ganancia proponente / aceptante |
|---|---|---|---|---|
| [1.1](logs/inst_01_rot_1/) | `Eve54` | Eve (Default) | David (Desperate) | +8 / +4 |
| [1.2](logs/inst_01_rot_2/) | `Eve244` | Eve (Greedy) | Charles (Desperate) | +12 / +1 |
| [1.3](logs/inst_01_rot_3/) | `Alice22` | Alice (Picky) | Bob (Desperate) | +6 / +4 |
| [1.4](logs/inst_01_rot_4/) | `Eve77` | Eve (Picky) | Alice (Desperate) | +12 / +4 |
| [1.5](logs/inst_01_rot_5/) | `Alice60` | Alice (Default) | Eve (Desperate) | +9 / +4 |
| [2.3](logs/inst_02_rot_3/) | `David2` | David (Greedy) | Bob (Desperate) | +3 / 0 |
| [2.4](logs/inst_02_rot_4/) | `Alice4`, `Alice97` | Alice (Desperate) | David (Lazy) | +3 / +4 (2 acuerdos) |
| [3.1](logs/inst_03_rot_1/) | `David24` | David (Desperate) | Alice (Greedy) | +30 / +5 |
| [3.1](logs/inst_03_rot_1/) | `Bob68` | Bob (Lazy) | Eve (Default) | +1 / +1 |
| [3.2](logs/inst_03_rot_2/) | `Eve77` | Eve (Greedy) | David (Default) | **+38** / +5 |
| [3.3](logs/inst_03_rot_3/) | `Eve52` | Eve (Lazy) | Charles (Default) | **+38** / +5 |
| [3.4](logs/inst_03_rot_4/) | `Bob26` | Bob (Default) | David (Lazy) | +30 / +5 |
| [3.5](logs/inst_03_rot_5/) | `Bob95` | Bob (Greedy) | David (Picky) | **+38** / +5 |
| [5.2](logs/inst_05_rot_2/) | `Eve6` | Eve (Greedy) | David (Default) | +7 / +4 |
| [5.3](logs/inst_05_rot_3/) | `Bob8`, `Bob139` | Bob (Desperate) | Eve (Lazy) | +8 / +10 (2 acuerdos) |
| [5.4](logs/inst_05_rot_4/) | `Charles18` | Charles (Greedy) | Alice (Desperate) | +22 / +1 |
| [5.5](logs/inst_05_rot_5/) | `Charles6` | Charles (Lazy) | David (Picky) | +7 / +4 |

En las 25 sesiones **ningún agente terminó con menos utilidad de la inicial**. En la instancia 1 aparece un
patrón muy marcado: en las 5 rotaciones el agente que acepta es el Desperate, aunque le toquen puestos
económicos distintos (utilidad inicial de 68 en cuatro sesiones y de 40 en otra).

## 5. Interpretación

### 5.1 Greedy explota a los agentes que conceden

Greedy (a1 = 1, a2 = 1) mantiene alta su aspiración propia y baja la del oponente durante casi toda la
sesión, así que **solo propone acuerdos muy favorables para sí**. En una población donde otros agentes
conceden rápido (Desperate y Lazy rebajan pronto lo que exigen, porque su a1 es alto), esos acuerdos
egoístas acaban siendo aceptados. De ahí que Greedy sea la estrategia que más propone con éxito (6
sesiones) y la que más gana proponiendo (+20 de media).

La instancia 3 lo muestra de forma casi experimental. El mismo acuerdo se repite en las 5 rotaciones y el
aceptante gana siempre +5, pero la ganancia del proponente depende de su a2:

| Proponente | a2 | Ganancia del proponente | Acciones del acuerdo |
|---|---|---|---|
| Greedy (rot. 2 y 5), Lazy (rot. 3) | 1 | **+38** | 28 |
| Desperate (rot. 1), Default (rot. 4) | 8 / 4 | +30 | 25–27 |

Con a2 bajo, el agente no necesita ofrecer más al oponente y se queda con un reparto más favorable. Con a2
alto, ofrece antes acuerdos "suficientemente altruistas" y se conforma con uno menos rentable para sí.

El manual advierte de que Greedy solo conviene con poca competencia o una posición fuerte. En este
experimento le favorece el entorno: siempre hay en la sesión un Desperate y un Lazy dispuestos a aceptar.
Si todos los agentes fueran Greedy, probablemente nadie cedería y habría muchos menos acuerdos. Ese caso no
se ha probado (sección 5.4).

### 5.2 Desperate cierra muchos acuerdos, pero gana poco

Desperate (a1 = 8, a2 = 8) rebaja muy pronto su aspiración propia, así que **acepta casi cualquier acuerdo
individualmente racional**, aunque le reporte poco. Por eso es la estrategia que más acuerdos cierra (12)
y la que gana algo en más sesiones (9), pero como aceptante solo obtiene +2,6 de media. Es exactamente lo
que describe el manual: *"concedes fast, even if this will yield low utility"*. El patrón de la instancia 1,
donde el aceptante es siempre el Desperate, es la consecuencia directa: los demás agentes no aceptan
acuerdos que solo les dan +4 sobre una utilidad de 68, pero el Desperate sí.

### 5.3 Picky busca demasiado y Lazy acepta demasiado

- **Picky** (a1 = 1, a2 = 8) solo propone planes que sean a la vez muy buenos para él y generosos para el
  oponente. En 30 s rara vez los encuentra: hace solo 38 propuestas (frente a más de 200 de Greedy, Lazy o
  Desperate) y es la estrategia que menos gana. El manual la recomienda cuando los buenos planes abundan; en
  este dominio, con un espacio de acuerdos enorme y poco tiempo, no es el caso.
- **Lazy** (a1 = 8, a2 = 1) rebaja pronto su aspiración propia, igual que Desperate, por lo que **acepta
  mucho**: envía 92 de los 132 mensajes ACCEPT de todo el experimento. Sin embargo, 87 de esas 92
  aceptaciones fueron a propuestas a tres bandas que el tercer participante nunca aceptó, así que no
  llegaron a ser vinculantes. Solo las 5 aceptaciones de propuestas bilaterales acabaron en acuerdo. Cuando
  propone, su a2 bajo le permite repartos favorables (+15,3 de media; +38 en la instancia 3).
- **Default** (2, 4) queda en una posición intermedia en casi todas las métricas, como cabe esperar.

### 5.4 Cautela con las conclusiones

- **La muestra es pequeña y muy desigual.** Solo hubo actividad en 16 de las 25 sesiones, y una instancia
  aporta el 59 % de la ganancia. Las diferencias de rango medio entre estrategias son pequeñas (de 2,75 a
  3,41) y no se pueden considerar estadísticamente significativas.
- **El resultado depende de la población.** Cada estrategia se ha evaluado frente a una mezcla fija de las
  otras cuatro. Greedy gana porque convive con agentes que conceden; en otra población (por ejemplo, todos
  Greedy) el resultado podría ser muy distinto. Un experimento complementario sería negociar cada instancia
  con los 5 agentes usando la misma estrategia, para medir el bienestar social de cada una.
- **Los valores de "bajo" y "alto" son una elección.** Se han usado 1 y 8; con otros valores las
  diferencias entre estrategias serían más o menos marcadas.

## 6. Conclusiones

- Se ha creado una nueva copia del paquete (`commodityMarket.myagent3`) en la que `MyNegotiator` recibe los
  grados de concesión en su constructor. Se detectó y corrigió que la librería recibe los parámetros en
  orden inverso al que sugiere el enunciado, y se verificó con los logs que cada agente usa los grados
  correctos.
- En 25 sesiones con las cinco estrategias compitiendo entre sí, **Greedy (a1 = 1, a2 = 1) obtuvo los
  mejores resultados**: el doble de ganancia media que cualquier otra estrategia, la mayoría como
  proponente. **Picky (1, 8) fue la peor**, porque apenas llegó a proponer en el tiempo disponible.
- Los resultados encajan con la caracterización del manual. Un **a2 bajo** produce repartos más egoístas
  (+38 frente a +30 en el mismo acuerdo), y un **a1 alto** hace aceptar acuerdos poco rentables (Desperate
  cierra más acuerdos que nadie, pero gana poco en cada uno).
- La pregunta del enunciado, *¿se obtienen mejores resultados con otros valores?*, tiene respuesta
  afirmativa para un agente individual en este entorno mixto: frente a los valores por defecto (2, 4), una
  configuración más exigente (1, 1) duplica la ganancia media. Pero la mejor estrategia depende de cómo
  negocien los demás, y con esta muestra la conclusión es indicativa, no definitiva.
