# Atividade Caixa Branca — Processamento de Pedidos (Cenário 3)

**Aluno(a):** Bianca França Marques
**Disciplina:** AS406TSN2 - UX/UI e Testes de Software
**Cenário:** 3 — Processamento de pedidos (`ProcessadorPedidos`)
**Métodos analisados:** `calcularAcrescimo(...)` e `processar(...)`

---

## 1. Introdução

Este trabalho analisa o código Java legado `ProcessadorPedidos`, que soma os preços de um pedido, aplica desconto para clientes VIP e adiciona um acréscimo conforme a forma de pagamento (PIX, CRÉDITO à vista ou parcelado).

O trabalho percorre as seguintes etapas:

1. Análise estática do código original.
2. Modelagem do fluxo de controle (um grafo por método), cálculo de V(G) e caminhos básicos.
3. Execução de testes sobre o original (que evidenciam as falhas do legado).
4. Criação de uma versão revisada e comparação entre as duas versões.

Os dois métodos interagem da seguinte forma: `processar` calcula o subtotal, aplica o desconto VIP e chama `calcularAcrescimo(pagamento, subtotal, parcelas)`. O total é a soma dos dois valores. Qualquer exceção lançada por `calcularAcrescimo` (por exemplo, `pagamento == null`) se propaga para dentro de `processar`. É por isso que existe a aresta excepcional 9→12 no grafo de `processar`.

### Estrutura do repositório

```
atividade-caixa-branca/
├── original/ProcessadorPedidos.java    # código-base sem alterações
├── revisado/ProcessadorPedidos.java    # código revisado
├── testes/                             # TestesOriginal.java e TestesRevisado.java
├── diagramas/                          # PNG e .drawio dos dois grafos
├── evidencias/                         # saídas e capturas dos testes
├── PLANO_DE_TESTE.xlsx                 # aba CAIXA BRANCO (ESTÁTICO)
└── README.md
```

---

## 2. Instruções de execução

Requisito: JDK 8 ou superior. Os comandos abaixo foram executados no PowerShell, na raiz do repositório.

**Versão original e seus testes:**

```powershell
javac -d out\original original\ProcessadorPedidos.java testes\TestesOriginal.java
java -cp out\original TestesOriginal
```

**Versão revisada e seus testes:**

```powershell
javac -d out\revisado revisado\ProcessadorPedidos.java testes\TestesRevisado.java
java -cp out\revisado TestesRevisado
```

As saídas foram salvas em `evidencias/saida_original.txt` e `evidencias/saida_revisado.txt`.

---

## 3. Análise estática

A análise completa está na planilha [`PLANO_DE_TESTE.xlsx`](PLANO_DE_TESTE.xlsx), aba **CAIXA BRANCO (ESTÁTICO)**, com 18 ocorrências. Os achados mais graves são:

| Local | Ocorrência | Severidade | Consequência |
|---|---|---|---|
| `processar`, `catch (RuntimeException e)` | Bloco `catch` vazio engole qualquer erro | Crítica | Falhas ocultas; o chamador não sabe o que aconteceu (T13, T14) |
| Atributo `aprovado` | Nunca volta a `false` depois de ser `true` | Crítica | Um pedido inválido após um válido retorna `true` (T16) |
| `processar`, `for` | Array vazio é aprovado com total 0 | Alta | Pedido sem itens aprovado (T11) |
| `processar`, `if (precos[i] >= 0)` | Preço negativo é ignorado em silêncio | Alta | Total incorreto sem aviso (T12) |
| `processar` | `precos == null` gera NPE que o `catch` esconde | Alta | Retorna `false` sem explicação (T13) |
| `calcularAcrescimo`, `switch` | `pagamento == null` gera NPE | Alta | Falha não controlada (T07) |
| `calcularAcrescimo`, `if (parcelas > 1)` | `parcelas <= 0` não é validado e cobra 3% | Alta | Valor financeiro incorreto (T05) |
| `calcularAcrescimo`, `case "CREDITO"` | `"credito"` em minúsculas cai no `default` com acréscimo 0 | Média | Perda de receita (T06) |
| `calcularAcrescimo`, `default` | Forma desconhecida (ex.: BOLETO) é aceita com acréscimo 0 | Média | Forma inválida aceita (T04) |
| Classe toda | `double` usado para valores monetários | Média | Erros de arredondamento |
| `processar`, `if (total >= 0)` | Condição sempre verdadeira, pois preços negativos são descartados antes | Baixa | Código morto (caminho P6 infactível) |

**Itens não aplicáveis ao código:** recursos externos (arquivos, conexões) e segurança (injeção, credenciais). A classe não usa arquivo, banco nem rede, então não há o que fechar nem o que proteger neste sentido.

---

## 4. Grafos de fluxo de controle

### 4.1 Convenções adotadas

- Cada nó representa um comando ou bloco de comandos sequenciais, ou uma decisão explícita.
- O nó 1 é a entrada. O nó de saída é o último de cada grafo.
- Rótulos **V** e **F** indicam o resultado de cada decisão.
- `break` e `return` foram contabilizados na topologia: todo `break` leva ao `return` seguinte, e todo `return` leva ao nó de saída.
- Arestas **tracejadas em vermelho** representam fluxos excepcionais.
- O grafo foi desenhado sobre o **código original**, antes das correções.

### 4.2 Grafo de `calcularAcrescimo`

![Grafo calcularAcrescimo](diagramas/grafo_calcularAcrescimo.png)

| Nó | Conteúdo |
|---|---|
| 1 | Entrada; `acrescimo = 0`; `switch (pagamento)` |
| 2 | `case "PIX"`: `acrescimo = 0; break;` |
| 3 | `case "CREDITO"`: decisão `if (parcelas > 1)` |
| 4 | `acrescimo = subtotal * 0.08` (parcelas > 1) |
| 5 | `acrescimo = subtotal * 0.03` (parcelas <= 1) |
| 6 | `return acrescimo` |
| 7 | `default`: `acrescimo = 0` |
| 8 | Saída |

**Arestas (E = 10):** 1→2, 1→3, 1→7, 3→4, 3→5, 2→6, 4→6, 5→6, 7→6, 6→8.

**Convenção do `switch`:** o `switch` com dois `case` e um `default` é tratado como uma decisão de três saídas, e conta como 2 decisões binárias equivalentes.

**Exceção não modelada:** `pagamento == null` lança `NullPointerException` na avaliação do `switch`. Essa aresta (1→8) **não foi desenhada** neste grafo. O comportamento é demonstrado pelo teste T07.

### 4.3 Grafo de `processar`

![Grafo processar](diagramas/grafo_processar.png)

| Nó | Conteúdo |
|---|---|
| 1 | Entrada; `subtotal = 0`; entrada no `try` |
| 2 | Condição do `for`: `i < precos.length` |
| 3 | `if (precos[i] >= 0)` |
| 4 | `subtotal += precos[i]` |
| 5 | Incremento `i++` |
| 6 | Primeira condição do `if`: `vip` |
| 7 | Segunda condição do `if`: `subtotal > 100` |
| 8 | `subtotal = subtotal * 0.90` |
| 9 | `total = subtotal + calcularAcrescimo(...)` |
| 10 | `if (total >= 0)` |
| 11 | `ultimoTotal = total; aprovado = true;` |
| 12 | Bloco `catch (RuntimeException e)` |
| 13 | `return aprovado` (saída) |

**Arestas normais (16):** 1→2, 2→3, 3→4, 3→5, 4→5, 5→2, 2→6, 6→7, 6→9, 7→8, 7→9, 8→9, 9→10, 10→11, 10→13, 11→13.

**Arestas excepcionais modeladas (3):**

- **2→12:** `precos == null` gera `NullPointerException` em `precos.length`.
- **9→12:** `pagamento == null` gera `NullPointerException` dentro de `calcularAcrescimo`.
- **12→13:** após o `catch` (vazio), o fluxo segue para `return aprovado`.

**Convenções aplicadas:**

- A condição composta `vip && subtotal > 100` foi dividida em dois nós (6 e 7), um por condição, por causa da avaliação em curto-circuito.
- O `for` possui o nó da condição (2) e o do incremento (5); a aresta 5→2 representa o retorno ao teste do laço.
- Foram modeladas **apenas** as exceções do tipo `NullPointerException` provenientes de `precos` e `pagamento`. Outras `RuntimeException` não foram modeladas.

---

## 5. Cálculo de V(G)

Fórmula: **V(G) = E − N + 2P**, com P = 1 (cada método tem um único componente conexo).

### `calcularAcrescimo`

- N = 8, E = 10, P = 1
- **V(G) = 10 − 8 + 2 = 4**
- **Verificação por decisões:** `switch` com 3 saídas (conta 2) + `if (parcelas > 1)` (conta 1) = 3, e 3 + 1 = **4**.
- **Verificação por regiões:** 3 regiões internas + 1 externa = **4**.

### `processar`

- N = 13, E = 19 (16 normais + 3 excepcionais), P = 1
- **V(G) = 19 − 13 + 2 = 8**
- **Verificação por decisões:** 5 decisões (nós 2, 3, 6, 7 e 10) + 2 desvios excepcionais (2→12 e 9→12) = 7, e 7 + 1 = **8**.

---

## 6. Caminhos básicos independentes

### `calcularAcrescimo` (4 caminhos)

| Caminho | Nós percorridos | Condição de execução | Teste |
|---|---|---|---|
| C1 | 1-2-6-8 | `pagamento = "PIX"` | T01 |
| C2 | 1-3-4-6-8 | `"CREDITO"` e `parcelas > 1` | T02, T06 |
| C3 | 1-3-5-6-8 | `"CREDITO"` e `parcelas <= 1` | T03, T05 |
| C4 | 1-7-6-8 | qualquer outra forma de pagamento (`default`) | T04 |

### `processar` (8 caminhos)

| Caminho | Nós percorridos | Condição de execução | Teste |
|---|---|---|---|
| P1 | 1-2-6-9-10-11-13 | array vazio (laço não executa) | T11 |
| P2 | 1-2-3-4-5-2-6-9-10-11-13 | preços válidos, sem VIP | T08, T15 |
| P3 | 1-2-3-5-2-6-9-10-11-13 | preço negativo (descartado) | T12 |
| P4 | 1-2-3-4-5-2-6-7-9-10-11-13 | VIP com subtotal <= 100 | T10 |
| P5 | 1-2-3-4-5-2-6-7-8-9-10-11-13 | VIP com subtotal > 100 | T09 |
| P6 | 1-2-6-9-10-13 | `total < 0` | **infactível** |
| P7 | 1-2-12-13 | `precos == null` | T13 |
| P8 | 1-2-6-9-12-13 | `pagamento == null` | T14 |

**Sobre P6 (infactível):** preços negativos são descartados no laço, portanto `subtotal` nunca é negativo. O desconto e o acréscimo também não são negativos, então `total >= 0` é sempre verdadeiro. A aresta 10→13 (F) nunca é percorrida, e a condição é código morto.

**Laços:** o conjunto não enumera todos os caminhos possíveis do laço. Ele cobre os casos de zero iterações (P1), uma ou mais iterações com preço válido (P2) e iteração com preço inválido (P3).

---

## 7. Matriz de casos de teste e resultados

Os mesmos 16 casos (T01 a T16) foram aplicados às duas versões. A única mudança de expectativa é o **T04** na versão revisada (a forma desconhecida passou a ser rejeitada; ver seção 8). Todos os testes partem de uma instância nova de `ProcessadorPedidos` (pré-condição: estado inicial, `ultimoTotal = 0`), exceto o T16.

| ID | Método | Caminho | Entrada | Esperado (original) | Observado — original | Situação — original |
|---|---|---|---|---|---|---|
| T01 | calcularAcrescimo | C1 | `"PIX", 100, 1` | 0.0 | 0.0 | PASSOU |
| T02 | calcularAcrescimo | C2 | `"CREDITO", 100, 2` | 8.0 | 8.0 | PASSOU |
| T03 | calcularAcrescimo | C3 | `"CREDITO", 100, 1` | 3.0 | 3.0 | PASSOU |
| T04 | calcularAcrescimo | C4 | `"BOLETO", 100, 1` | 0.0 | 0.0 | PASSOU |
| T05 | calcularAcrescimo | C3 (erro) | `"CREDITO", 100, 0` | IllegalArgumentException | retornou 3.0 | FALHOU |
| T06 | calcularAcrescimo | C2 (borda) | `"credito", 100, 2` | 8.0 | 0.0 | FALHOU |
| T07 | calcularAcrescimo | exceção | `null, 100, 1` | IllegalArgumentException | NullPointerException | FALHOU |
| T08 | processar | P2 | `{50, 50}, "PIX", false, 1` | total = 100.0 | retorno=true, total=100.0 | PASSOU |
| T09 | processar | P5 | `{200}, "PIX", true, 1` | total = 180.0 | retorno=true, total=180.0 | PASSOU |
| T10 | processar | P4 | `{100}, "PIX", true, 1` | total = 100.0 | retorno=true, total=100.0 | PASSOU |
| T11 | processar | P1 | `{}, "PIX", false, 1` | IllegalArgumentException | retornou true | FALHOU |
| T12 | processar | P3 | `{-10, 50}, "PIX", false, 1` | IllegalArgumentException | retornou true | FALHOU |
| T13 | processar | P7 | `null, "PIX", false, 1` | IllegalArgumentException | retornou false | FALHOU |
| T14 | processar | P8 | `{10}, null, false, 1` | IllegalArgumentException | retornou false | FALHOU |
| T15 | processar + calcularAcrescimo | P2 + C2 | `{100}, "CREDITO", false, 3` | total = 108.0 | retorno=true, total=108.0 | PASSOU |
| T16 | estado entre chamadas | P2 e depois P7 | 1) `{100}, "PIX"`; 2) `null, "PIX"` na mesma instância | false ou IllegalArgumentException | retornou true | FALHOU |

**Resumo — original: 8 passaram, 8 falharam.** As falhas (T05, T06, T07, T11, T12, T13, T14, T16) demonstram os defeitos do legado, explicados na seção 3.

**Evidência (original):** `evidencias/saida_original.txt` e captura de tela `evidencias/t1-t16.png`.

### Resultado na versão revisada

| ID | Esperado (revisado) | Observado — revisado | Situação — revisado |
|---|---|---|---|
| T01 | 0.0 | 0 | PASSOU |
| T02 | 8.0 | 8.00 | PASSOU |
| T03 | 3.0 | 3.00 | PASSOU |
| T04 | IllegalArgumentException (**regra alterada**) | IllegalArgumentException | PASSOU |
| T05 | IllegalArgumentException | IllegalArgumentException | PASSOU |
| T06 | 8.0 | 8.00 | PASSOU |
| T07 | IllegalArgumentException | IllegalArgumentException| PASSOU |
| T08 | total = 100.0 |total=100.0, ultimoTotal=100.0 | PASSOU |
| T09 | total = 180.0 | total=100.0, ultimoTotal=100.0 | PASSOU |
| T10 | total = 100.0 | total=100.0, ultimoTotal=100.0 | PASSOU |
| T11 | IllegalArgumentException | IllegalArgumentException | PASSOU |
| T12 | IllegalArgumentException | IllegalArgumentException |PASSOU |
| T13 | IllegalArgumentException | IllegalArgumentException | PASSOU |
| T14 | IllegalArgumentException | IllegalArgumentException | PASSOU |
| T15 | total = 108.0 | total=108.00, ultimoTotal=108.00 | PASSOU |
| T16 | IllegalArgumentException e `ultimoTotal = 100` | IllegalArgumentException, ultimoTotal=100.0 | PASSOU |

**Resumo — revisado:** _PREENCHER (ex.: "16 passaram, 0 falharam")_.
**Evidência (revisado):** `evidencias/saida_revisado.txt` e captura de tela correspondente.

### 7.1 Condições difíceis de induzir e test doubles

Neste código não há banco de dados, arquivo, relógio nem rede. Os desvios excepcionais dependem apenas de `null` em `precos` e `pagamento`, que são fáceis de induzir (T13, T14, T07).

- **P6** não pode ser induzido, porque é infactível (seção 6).
- Se os preços ou a forma de pagamento viessem de uma fonte externa (repositório, serviço), as falhas de leitura seriam simuladas com um **stub** ou **mock** (por exemplo, Mockito) que lançasse exceção, e a classe receberia essa dependência por injeção.

---

## 8. Correções implementadas e comparação antes/depois

### 8.1 Correções

| Problema do original | Correção na versão revisada |
|---|---|
| `catch (RuntimeException)` vazio | Removido. Erros viram `IllegalArgumentException` explícita, com mensagem. |
| Flag `aprovado` nunca volta a `false` (T16) | Atributo eliminado. `processar` devolve o total e a falha é uma exceção. |
| Uso de `double` para dinheiro | `BigDecimal` com `RoundingMode.HALF_UP` e 2 casas decimais. |
| Array vazio, `null`, preço negativo, NaN/Infinity | Validados no início de `processar`. |
| `parcelas <= 0` aceito | Rejeitado em `calcularAcrescimo`. |
| `pagamento == null` gerava NPE | Validado e rejeitado com `IllegalArgumentException`. |
| `"credito"` em minúsculas cobrava 0 | `pagamento.trim().toUpperCase(Locale.ROOT)`. |
| `default` silencioso (BOLETO = 0) | Forma desconhecida rejeitada. **Mudança de regra de negócio**; o T04 foi alterado para refletir isso. |
| Estado alterado antes de validar tudo | `ultimoTotal` só é atribuído no final, depois de todas as validações. |
| Números mágicos (0.08, 0.03, 0.90, 100) | Constantes nomeadas. |
| `total >= 0` (código morto) | Verificação removida. |
| Sem documentação | Javadoc em todos os métodos. |

**Mudança de assinatura:** `processar` retornava `boolean` e agora retorna `BigDecimal`. `calcularAcrescimo` passou a receber e retornar `BigDecimal`. Por isso o `TestesRevisado` usa `BigDecimal` nas chamadas.

### 8.2 Comparação

| Critério | Original | Revisado |
|---|---|---|
| Segurança / robustez de entrada | Entradas inválidas aceitas ou causam NPE | Todas as entradas inválidas rejeitadas com exceção explícita |
| Confiabilidade | Estado inconsistente (T16); resultado depende de chamadas anteriores | Estado só muda em caso de sucesso |
| Tratamento de erros | `catch` vazio esconde falhas | Sem captura vazia; erros visíveis ao chamador |
| Precisão numérica | `double` | `BigDecimal` com arredondamento definido |
| Legibilidade | Sem comentários, números e strings mágicos | Javadoc e constantes nomeadas |
| Testes | 8 passam, 8 falham | _PREENCHER_ |
| Complexidade ciclomática | `calcularAcrescimo` = 4; `processar` = 8 | Aumentou (ver abaixo) |

**Sobre V(G) na versão revisada** (contagem de condições simples, com `&&` e `||` contando cada operando; sem as arestas excepcionais, pois não há mais `catch`):

- `calcularAcrescimo`: 7 decisões (`pagamento == null`; `subtotal == null`; `subtotal.signum() < 0`; `parcelas < 1`; 2 do `switch`; 1 do operador ternário), então **V(G) = 8**.
- `processar`: 8 decisões (`precos == null`; `length == 0`; `for`; 3 condições de `NaN`/`Infinite`/`< 0`; `vip`; `subtotal > 100`), então **V(G) = 9**.

O aumento é esperado e permitido: as validações adicionam caminhos, mas cada um deles trata um erro que antes passava despercebido. Como a complexidade aumentou, o conjunto de testes da versão revisada precisa cobrir esses novos caminhos, o que T05, T07 e T11 a T14 fazem em parte.

---

## 9. Limitações

- Os testes são um programa de testes repetível escrito à mão, sem JUnit.
- Os testes comparam números com tolerância de 0,001, e os valores usados são todos inteiros, o que não exercita casos de arredondamento com centavos.
- As entradas de preço de `processar` continuam sendo `double[]`, convertidas para `BigDecimal` com `BigDecimal.valueOf`.
- A regra do BOLETO foi alterada por decisão de melhoria (rejeitar em vez de aceitar com acréscimo 0); em um sistema real isso exigiria validação com o responsável pelo negócio.
- Concorrência e múltiplas threads não foram testadas.
- No grafo de `calcularAcrescimo`, a exceção de `pagamento == null` não foi modelada.
- Os V(G) da versão revisada foram calculados por contagem de decisões, sem desenho de novos grafos.

---

## 10. Conclusão

A análise do código original mostrou falhas sérias: um `catch` vazio, um estado (`aprovado`) que nunca é reiniciado, ausência de validação de entrada e uso de `double` para dinheiro. Oito dos dezesseis testes falharam no original, o que confirma tecnicamente esses problemas.

A versão revisada corrige os problemas de maior risco sem esconder erros: entradas inválidas geram exceções explícitas, o estado só muda quando o processamento termina com sucesso e os valores monetários usam `BigDecimal`. A complexidade ciclomática aumentou, mas isso reflete o tratamento de casos que o original ignorava. _PREENCHER com o resultado final dos testes da versão revisada._

## Referências

- McCabe, T. J. A Complexity Measure. *IEEE Transactions on Software Engineering*, 1976.
- Material da disciplina sobre testes de caixa branca e complexidade ciclomática.
- Diagramas feitos no diagrams.net (draw.io).
