# Ejercicio 2: mejora de la cota superior (`calculateUpperBound`)

## Enunciado

> *Manual NB3, sección 5: Exercises, Exercise 2*
>
> Make a copy of the `commodityMarket.agent` package so that you can adapt the agent and change the name
> of the `Negotiator` class to whatever you like, for example `MyNegotiator`.
>
> Let us improve the `calculateUpperBound()` method in the `CmNB3Algorithm` class. In the current
> implementation the upper bound of an agent x is calculated by assuming that all other agent will give
> all their assets to that agent x. However, it does not make sense to make a deal in which agent x
> receives a commodity c from agent y and at the same time gives some units of commodity c to another
> agent z. Therefore, we have excluded those commodities for which agent x has already appeared as a
> supplier in the same branch.
>
> The same reasoning can also be applied for the other agents: if some agent y already appears as a
> consumer of commodity c in the branch, then he will not also appear as a supplier lower in the branch.
> Therefore we can ignore transactions in which such an agent gives this commodity to agent x. **Your
> task is therefore to adapt `calculateUpperBound()` such that it will also skip such transactions.**

Como en el ejercicio 1, se mantienen en inglés los nombres de las materias primas.

## 1. Implementación

### 1.1 Paquete copiado

Siguiendo el enunciado, se ha copiado el paquete `commodityMarket.agent` en
[`commodityMarket.myagent`](../../src/commodityMarket/myagent/). El paquete original no se ha modificado.

| Clase | Cambios respecto al original |
|---|---|
| `CmAction`, `CmWorldState` | Ninguno (solo el `package`) |
| `MyNegotiator` | `Negotiator` renombrado; al terminar imprime estadísticas de la cota (línea `NB3STATS`) |
| `CmNB3Algorithm` | Nueva `calculateUpperBound()` y estadísticas para medir su efecto |
| `RunMarketAndFiveAgents` | Puede guardar y recargar una instancia del mercado, y lanzar 5 agentes originales o 5 `MyNegotiator`. Así ambos negocian sobre la misma instancia |

### 1.2 La nueva cota superior

La cota del agente de ejemplo supone que todos los demás agentes le dan **todo** lo que tienen a x,
salvo las mercancías que x ya ha suministrado en la rama. La nueva versión añade la regla del
enunciado: tampoco se suman las unidades de c de un agente y que **ya ha consumido c** en la rama.

```java
for(int otherAgentID = 0; otherAgentID < currentAssets.NUM_AGENTS; otherAgentID++){
    if(otherAgentID == agentID) continue;

    for(int commodity = 0; commodity < currentAssets.NUM_COMMODITIES; commodity++){

        // (1) Regla original: agentID ya ha suministrado esta mercancía en la rama.
        if(hasSupplied(agentID, commodity, branch)) continue;

        int units = currentAssets.getAssets(otherAgentID, commodity);
        maxAssetsOriginal[commodity] += units;

        // (2) EJERCICIO 2: otherAgentID ya ha consumido esta mercancía en la rama,
        //     así que nunca aparecerá más abajo como su proveedor.
        if(hasConsumed(otherAgentID, commodity, branch)) continue;

        maxAssetsImproved[commodity] += units;
    }
}
int ubOriginal = preferenceProfile.calculateValue(agentID, maxAssetsOriginal);
int ubImproved = preferenceProfile.calculateValue(agentID, maxAssetsImproved);
...
return ubImproved;
```

La búsqueda usa siempre la cota mejorada. La original se calcula en el mismo recorrido solo para
medir cuánto cambia (sección 3.5).

### 1.3 Por qué la nueva cota sigue siendo válida

Una cota superior solo es útil si nunca subestima: tiene que ser mayor o igual que la utilidad de
cualquier acuerdo que cuelgue del nodo. Si no, se podarían acuerdos buenos.

La regla nueva es segura porque el propio árbol ya prohíbe esas transferencias. Al generar los hijos
de un nodo, `checkDoubleRole()` descarta que un agente que ha **recibido** la mercancía c en la rama
aparezca después **suministrando** c, y viceversa. Por tanto, si y ya consumió c, ningún descendiente
del nodo contiene una acción "y da c a x". Quitar esas unidades de la cota no deja fuera ningún
acuerdo alcanzable.

Además se ha comprobado empíricamente. Activando una verificación opcional, en cada nodo se comprobó
que ambas cotas eran mayores o iguales que la utilidad del propio plan del nodo, e(ν). En 3 sesiones de
validación (unas **950.000 comprobaciones**) no hubo **ninguna violación**, ni con la cota original ni
con la mejorada.

## 2. Diseño del experimento

Para comparar las dos versiones se ha usado un **diseño emparejado**:

- Se generaron **10 instancias aleatorias** del mercado (activos y requisitos), guardadas en
  [`instancias/`](instancias/).
- Cada instancia se negoció **dos veces** durante 30 s: una con **5 agentes originales** (cota original)
  y otra con **5 `MyNegotiator`** (cota mejorada). El orden se alternó entre instancias.
- Comparar sobre la misma instancia elimina la mayor fuente de variación: entre instancias hay
  diferencias enormes, y muchas no admiten ningún acuerdo rentable.


Hay variación que no se puede controlar:

- **Ruido en los modelos de los oponentes:** el Notario añade un ruido aleatorio distinto en cada
  sesión a los requisitos que cada agente recibe de los demás.
- **Temporización de los hilos:** la búsqueda depende del tiempo de CPU que recibe cada agente, así que
  el número de nodos explorados varía de una sesión a otra.
- **Nombres de los agentes:** el Notario asigna los nombres (Alice, Bob…) por orden de conexión, que
  cambia en cada ejecución. La instancia es la misma a nivel de agentes, pero un mismo agente puede
  llamarse distinto en las dos sesiones. Por ejemplo, en la instancia 8 ambas versiones cerraron el mismo
  acuerdo (el mismo intercambio y la misma ganancia), pero el proponente se llama Eve en una sesión y Bob
  en la otra.

En [`logs/`](logs/) están,
para cada sesión, el `server.log`, el `console.log` (con la tabla de utilidades y, en las sesiones de
`MyNegotiator`, las estadísticas `NB3STATS`) y los `<Agente>_nego.log`. Los `<Agente>_search.log` no se
incluyen porque ocupan cientos de MB por sesión. Los mensajes se han contado con el mismo criterio que en
el ejercicio 1 (bloques `received message` e IDs de propuesta distintos).

## 3. Resultados

Esta sección presenta los datos de las 20 sesiones, siendo sus causas analizadas en la
[sección 4](#4-interpretación).

### 3.1 Comparación por instancia

La siguiente tabla muestra, para cada instancia, las propuestas, aceptaciones, acuerdos confirmados y
la ganancia total de utilidad (suma de lo que ganan todos los agentes) con cada versión del agente:

| Inst. | Logs | Propuestas (orig. / mejor.) | ACCEPT (orig. / mejor.) | Acuerdos (orig. / mejor.) | Ganancia (orig. / mejor.) | Mejor versión |
|---|---|---|---|---|---|---|
| 1 | [orig.](logs/inst_01_original/) · [mejor.](logs/inst_01_my/) | 0 / 0 | 0 / 0 | 0 / 0 | 0 / 0 | = (sin actividad) |
| 2 | [orig.](logs/inst_02_original/) · [mejor.](logs/inst_02_my/) | 16 / 45 | 0 / 7 | 0 / 0 | 0 / 0 | = |
| 3 | [orig.](logs/inst_03_original/) · [mejor.](logs/inst_03_my/) | 0 / 0 | 0 / 0 | 0 / 0 | 0 / 0 | = (sin actividad) |
| 4 | [orig.](logs/inst_04_original/) · [mejor.](logs/inst_04_my/) | 24 / 27 | 4 / 5 | 1 / 1 | 9 / **11** | **Mejorada** |
| 5 | [orig.](logs/inst_05_original/) · [mejor.](logs/inst_05_my/) | 21 / 21 | 5 / 5 | 1 / 1 | 5 / 5 | = (mismo acuerdo) |
| 6 | [orig.](logs/inst_06_original/) · [mejor.](logs/inst_06_my/) | 0 / 0 | 0 / 0 | 0 / 0 | 0 / 0 | = (sin actividad) |
| 7 | [orig.](logs/inst_07_original/) · [mejor.](logs/inst_07_my/) | 12 / 7 | 1 / 1 | 1 / 1 | 3 / 3 | = (misma ganancia) |
| 8 | [orig.](logs/inst_08_original/) · [mejor.](logs/inst_08_my/) | 10 / 10 | 1 / 1 | 1 / 1 | 20 / 20 | = (mismo acuerdo) |
| 9 | [orig.](logs/inst_09_original/) · [mejor.](logs/inst_09_my/) | 25 / 25 | 3 / 5 | 1 / 1 | 17 / 17 | = (mismo acuerdo) |
| 10 | [orig.](logs/inst_10_original/) · [mejor.](logs/inst_10_my/) | 0 / 70 | 0 / 1 | 0 / **1** | 0 / **22** | **Mejorada** |

La versión mejorada obtiene un resultado mejor en 2 instancias: en la 10 cierra un acuerdo (+22) donde
la original no hace ninguna propuesta, y en la 4 cierra un acuerdo algo más rentable (+11 frente a +9).
La versión original no gana en ninguna. En las 8 restantes empatan, en 4 ninguna versión llega a
acuerdo, y en 3 (instancias 5, 8 y 9) cierran exactamente el mismo acuerdo económico.

### 3.2 Totales

La siguiente tabla agrega las 10 sesiones de cada versión:

| Métrica | Original | Mejorada | Diferencia |
|---|---|---|---|
| Sesiones con alguna propuesta | 6 | 7 | +1 |
| Propuestas | 108 | 205 | ×1,9 |
| Mensajes ACCEPT | 14 | 25 | ×1,8 |
| Acuerdos confirmados | 5 | 6 | +1 |
| Sesiones con acuerdo | 5 / 10 | 6 / 10 | +1 |
| Ganancia total de utilidad | 54 | 78 | +24 (+44 %) |
| Acuerdos ILLEGAL | 0 | 0 | — |

Con la cota mejorada los agentes hacen casi el doble de propuestas y de aceptaciones, cierran acuerdo en
una sesión más y obtienen un 44 % más de ganancia total. Casi toda esa diferencia (+22 de +24) procede de
la instancia 10, donde solo la versión mejorada llegó a proponer.

### 3.3 Acuerdos confirmados

La siguiente tabla detalla los acuerdos de cada sesión. Cabe mencionar que los nombres pueden cambiar entre
las dos sesiones de una misma instancia (sección 2).

| Inst. | Versión | Acuerdo | Contenido | Utilidad de los participantes |
|---|---|---|---|---|
| 4 | Original | `Bob14` | Bob da 9 Grain; Eve da 80 Oil (8 acciones de 10) | Bob 13→21 (+8), Eve 5→6 (+1) |
| 4 | Mejorada | `Charles18` | Charles da 9 Grain; Alice da 100 Oil (10 acciones de 10) | Charles 13→23 (+10), Alice 5→6 (+1) |
| 5 | Original | `David4` | David da 7 Iron; Eve da 30 Oil (3 acciones de 10) | David 12→17 (+5), Eve 6→6 (0) |
| 5 | Mejorada | `Charles4` | Charles da 7 Iron; Alice da 30 Oil (3 acciones de 10) | Charles 12→17 (+5), Alice 6→6 (0) |
| 7 | Original | `Charles7` | Charles da 7 Iron; Eve da 70 Wood (7 acciones de 10) | Charles 95→95 (0), Eve 12→15 (+3) |
| 7 | Mejorada | `David3` | David da 7 Iron; Charles da 30 Wood (3 acciones de 10) | David 95→95 (0), Charles 12→15 (+3) |
| 8 | Original | `Eve11` | Eve da 4 Grain; David da 110 Wood (11 acciones de 10) | Eve 43→62 (+19), David 4→5 (+1) |
| 8 | Mejorada | `Bob11` | Bob da 4 Grain; Alice da 110 Wood (11 acciones de 10) | Bob 43→62 (+19), Alice 4→5 (+1) |
| 9 | Original | `Charles24` | Charles da 6 Iron; Alice da 130 Grain (13 acciones de 10) | Charles 9→25 (+16), Alice 9→10 (+1) |
| 9 | Mejorada | `Bob24` | Bob da 6 Iron; David da 130 Grain (13 acciones de 10) | Bob 9→25 (+16), David 9→10 (+1) |
| 10 | Mejorada | `Alice88` | Alice da 10 Oil; Eve da 200 Iron (20 acciones de 10) | Alice 6→26 (+20), Eve 19→21 (+2) |

Las dos versiones encuentran a menudo el mismo acuerdo. En las instancias 5, 8 y 9 coinciden el
intercambio, la ganancia de cada participante e incluso el número de la propuesta. En la instancia 4 la
versión mejorada encontró una variante con 20 unidades más de Oil, que da al proponente +10 en lugar de
+8.

Todos los acuerdos son bilaterales y **ningún agente termina peor de lo que empezó**. A diferencia del
ejercicio 1, en 3 acuerdos uno de los participantes no gana nada (queda igual). Ocurre en las
instancias 5 y 7, con ambas versiones, así que no lo provoca la nueva cota. Una explicación probable es
que la utilidad es entera: un intercambio puede mejorar las existencias de una mercancía sin llegar a
sumar un dólar completo. Además, los modelos de los oponentes llevan ruido, así que la utilidad que un
agente estima para el otro no siempre coincide con la real.

### 3.4 Volumen de búsqueda

La siguiente tabla compara los nodos explorados por sesión (suma de los 5 agentes, contados en los
`<Agente>_search.log`) con los del ejercicio 1:

| | Ejercicio 1 (original) | Ejercicio 2, original | Ejercicio 2, mejorada |
|---|---|---|---|
| Sesiones | 7 | 10 | 10 |
| Nodos por sesión (mín. – máx.) | 164.081 – 841.559 | 159.326 – 1.004.321 | 222.966 – 1.305.790 |
| Nodos por sesión (media) | 389.069 | 402.288 | 479.876 |

El volumen de búsqueda es del mismo orden en los tres casos, así que los resultados son comparables con
los del ejercicio 1. La diferencia entre sesiones es grande y no sigue un patrón según la versión ya que en
unas instancias explora más la original (la 5: 1.004.321 frente a 307.126) y en otras la mejorada (la 4:
557.820 frente a 1.305.790). Depende de la temporización y de la forma del árbol en cada sesión.

### 3.5 Efecto de la mejora sobre la cota

`MyNegotiator` calcula en cada nodo tanto la cota original como la mejorada, lo que permite medir
directamente cuánto cambia. La siguiente tabla resume las 10 sesiones con la versión mejorada:

| Inst. | Cotas calculadas | Cotas más ajustadas | Cota media original | Cota media mejorada | Reducción media |
|---|---|---|---|---|---|
| 1 | 785.323 | 8,1 % | 99,6 | 97,0 | 2,6 % |
| 2 | 715.671 | 30,2 % | 120,6 | 115,3 | 4,4 % |
| 3 | 527.587 | 9,6 % | 111,6 | 109,3 | 2,0 % |
| 4 | 2.960.829 | 2,0 % | 84,4 | 83,9 | 0,6 % |
| 5 | 865.924 | 2,1 % | 100,5 | 100,3 | 0,2 % |
| 6 | 751.386 | 2,8 % | 108,4 | 107,8 | 0,6 % |
| 7 | 878.565 | 2,6 % | 108,3 | 107,4 | 0,8 % |
| 8 | 1.375.493 | 10,7 % | 73,0 | 70,7 | 3,0 % |
| 9 | 1.289.893 | 4,3 % | 69,3 | 68,9 | 0,5 % |
| 10 | 1.747.865 | 16,9 % | 105,6 | 102,8 | 2,6 % |
| **Total** | **11.898.536** | **8,0 %** | **93,4** | **91,8** | **1,6 %** |

Se calcula una cota por cada agente que participa en el nodo, por eso hay más cotas que nodos. La cota
mejorada es más ajustada en el 8,0 % de los cálculos (hasta el 30,2 % en la instancia 2), pero de media
solo baja un 1,6 %. Es importante mencionar que **no ha podado ningún nodo adicional** dado que en ningún caso la mejora hizo
que la cota quedara por debajo del valor de reserva cuando la original no lo hacía.

## 4. Interpretación

### 4.1 Por qué la mejora no poda más nodos

Un nodo se poda cuando la cota superior de algún participante queda por debajo de su valor de reserva
(sección 2.3 del manual). La utilidad de un agente la marca la materia prima que más le escasea:

$$u(x) = \min_{j \,:\, \delta_{x,j} > 0} \left\lfloor \frac{\gamma_{x,j}}{\delta_{x,j}} \right\rfloor$$

y la cota supone que los otros cuatro agentes le dan todo lo que tienen (hasta 300 unidades de cada
mercancía por agente). Por eso la cota media ronda los 90–100 dólares, mientras que los valores de
reserva están típicamente entre 5 y 40.

La regla del ejercicio solo descuenta las unidades de **una** mercancía de **un** agente (el que ya la
consumió), y solo cambia la cota si esa mercancía es justo la que más le escasea a x. Aun entonces, los
otros tres agentes siguen aportando cientos de unidades, así que la cota baja pero casi nunca cruza el
valor de reserva. Además, la regla solo actúa cuando la rama contiene al menos una acción completa. En los
primeros niveles del árbol, donde podar ahorraría más trabajo, las dos cotas son idénticas.

### 4.2 Por qué, aun así, cambia el comportamiento

La cota superior no solo sirve para podar. La heurística de expansión de NB3 multiplica, para cada
oponente, la **probabilidad estimada de que acepte** el acuerdo, y la librería calcula esa probabilidad
a partir de la cota superior del oponente, su cota inferior, su valor de reserva y el nivel de aspiración.
Una cota más ajustada cambia esas probabilidades y, por tanto, el orden en que se exploran los nodos.
Con la cota mejorada, la búsqueda deja de priorizar ramas cuyo atractivo para el oponente estaba
sobrestimado. Eso es coherente con lo observado ya que consigue más propuestas, más aceptaciones y algún
acuerdo que la versión original no llega a encontrar (instancia~10) o encuentra en una variante peor
(instancia 4).

### 4.3 Cautela con las conclusiones

- **La muestra es pequeña.** Con 10 instancias, 2 victorias de la mejorada frente a 0 de la original no es
  estadísticamente concluyente (prueba de signos, p = 0,5). En una ejecución previa sobre las mismas 10
  instancias, en condiciones de menor potencia de cálculo, el balance fue de 3 a 1 a favor de la mejorada.
  Juntando ambas, 5 a 1 (p ≈ 0,22), la tendencia se repite, pero sigue sin ser concluyente.
- **Hay variación que no depende de la cota.** El ruido en los modelos de los oponentes y la temporización
  de los hilos cambian en cada sesión. En esa ejecución previa, por ejemplo, la instancia 6 dio un acuerdo
  de +44 con la versión original y ninguno con la mejorada, mientras que en esta ninguna de las dos llegó a
  proponer.
- **Las coincidencias exactas son una buena señal.** En las instancias 5, 8 y 9 ambas versiones cerraron
  el mismo acuerdo. Indica que, cuando la cota apenas cambia la exploración, las dos versiones se comportan
  igual, como cabe esperar de una mejora que no altera la lógica de negociación.

## 5. Conclusiones

Se ha implementado la mejora pedida en `calculateUpperBound()`, en una copia del paquete del agente
  (`commodityMarket.myagent`, con `MyNegotiator`). Se ha justificado formalmente y comprobado
  empíricamente que la nueva cota sigue siendo válida. A continuación se muestran algunas conclusiones sobre el análisis de los resultados obtenidos:
- La cota mejorada es más ajustada en el 8 % de los cálculos, pero la reducción media es pequeña (1,6 %) y
  no produce podas adicionales, porque la cota de partida es muy holgada.
- En el experimento emparejado, con un volumen de búsqueda comparable al del ejercicio 1, la versión
  mejorada hizo casi el doble de propuestas, cerró acuerdo en una sesión más y obtuvo un 44 % más de
  ganancia total, sin empeorar en ninguna instancia. El efecto se debe a una mejor ordenación de la
  búsqueda, no a la poda, y con 10 instancias la tendencia es favorable pero no concluyente.
- Para que la cota pode de verdad habría que ajustarla mucho más, por ejemplo:
  - **Orden de los proveedores:** el árbol ordena las acciones por proveedor, así que un agente con un ID
    menor que el último proveedor de la rama ya no puede dar nada más.
  - **Racionalidad de quien da:** un agente nunca cederá las unidades de una mercancía que necesita por
    debajo de lo que exige su valor de reserva.
