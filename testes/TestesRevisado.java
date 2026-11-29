import revisado.ProcessadorPedidos;

import java.math.BigDecimal;

/**
 * Programa de testes repetivel para a versao REVISADA de ProcessadorPedidos.
 * Usa os mesmos casos T01 a T16 do TestesOriginal. A unica mudanca de
 * expectativa e o T04: a forma desconhecida agora e rejeitada.
 */
public class TestesRevisado {

    static int passou = 0;
    static int falhou = 0;

    /** Uma acao que pode lancar excecao (usada nos testes de erro). */
    interface Acao {
        Object executar() throws Exception;
    }

    /** Imprime uma linha de resultado e atualiza os contadores. */
    static void registrar(String id, String descricao, String esperado,
                          String observado, boolean ok) {
        System.out.println(id + " | " + descricao
                + " | esperado: " + esperado
                + " | observado: " + observado
                + " | " + (ok ? "PASSOU" : "FALHOU"));
        if (ok) {
            passou++;
        } else {
            falhou++;
        }
    }

    static boolean igual(BigDecimal a, double b) {
        return Math.abs(a.doubleValue() - b) < 0.001;
    }

    static BigDecimal valor(int v) {
        return BigDecimal.valueOf(v);
    }

    /** Testa calcularAcrescimo e compara o valor retornado. */
    static void testaAcrescimo(String id, String descricao, String pagamento,
                               int subtotal, int parcelas, double esperado) {
        ProcessadorPedidos p = new ProcessadorPedidos();
        String observado;
        boolean ok;
        try {
            BigDecimal r = p.calcularAcrescimo(pagamento, valor(subtotal), parcelas);
            observado = r.toString();
            ok = igual(r, esperado);
        } catch (Exception e) {
            observado = e.getClass().getSimpleName();
            ok = false;
        }
        registrar(id, descricao, String.valueOf(esperado), observado, ok);
    }

    /** Testa processar: compara o total retornado e o de getUltimoTotal. */
    static void testaProcessar(String id, String descricao, double[] precos,
                               String pagamento, boolean vip, int parcelas,
                               double totalEsperado) {
        ProcessadorPedidos p = new ProcessadorPedidos();
        String observado;
        boolean ok;
        try {
            BigDecimal r = p.processar(precos, pagamento, vip, parcelas);
            BigDecimal ultimo = p.getUltimoTotal();
            observado = "total=" + r + ", ultimoTotal=" + ultimo;
            ok = igual(r, totalEsperado) && igual(ultimo, totalEsperado);
        } catch (Exception e) {
            observado = e.getClass().getSimpleName();
            ok = false;
        }
        registrar(id, descricao, "total=" + totalEsperado, observado, ok);
    }

    /** Testa um caso que deve lancar IllegalArgumentException. */
    static void esperaExcecao(String id, String descricao, Acao acao) {
        String observado;
        boolean ok;
        try {
            Object r = acao.executar();
            observado = "nenhuma excecao (retornou " + r + ")";
            ok = false;
        } catch (IllegalArgumentException e) {
            observado = "IllegalArgumentException";
            ok = true;
        } catch (Exception e) {
            observado = e.getClass().getSimpleName();
            ok = false;
        }
        registrar(id, descricao, "IllegalArgumentException", observado, ok);
    }

    public static void main(String[] args) {
        System.out.println("=== TESTES DA VERSAO REVISADA ===");

        // ---------- calcularAcrescimo (caminhos C1 a C4) ----------
        testaAcrescimo("T01", "PIX nao tem acrescimo (C1)",
                "PIX", 100, 1, 0.0);
        testaAcrescimo("T02", "credito parcelado 2x = 8% (C2)",
                "CREDITO", 100, 2, 8.0);
        testaAcrescimo("T03", "credito 1x = 3% (C3, limite parcelas=1)",
                "CREDITO", 100, 1, 3.0);

        // MUDANCA DE REGRA: no original BOLETO retornava 0.0; agora e rejeitado.
        esperaExcecao("T04", "forma desconhecida BOLETO deve ser rejeitada (C4)",
                () -> new ProcessadorPedidos().calcularAcrescimo("BOLETO", valor(100), 1));

        esperaExcecao("T05", "parcelas = 0 deve ser rejeitada",
                () -> new ProcessadorPedidos().calcularAcrescimo("CREDITO", valor(100), 0));

        testaAcrescimo("T06", "'credito' em minusculo deve ser tratado como CREDITO",
                "credito", 100, 2, 8.0);

        esperaExcecao("T07", "pagamento null deve ser rejeitado",
                () -> new ProcessadorPedidos().calcularAcrescimo(null, valor(100), 1));

        // ---------- processar (caminhos P1 a P8) ----------
        testaProcessar("T08", "PIX sem VIP, soma dos precos (P2)",
                new double[]{50, 50}, "PIX", false, 1, 100.0);
        testaProcessar("T09", "VIP com subtotal > 100 ganha 10% (P5)",
                new double[]{200}, "PIX", true, 1, 180.0);
        testaProcessar("T10", "VIP com subtotal = 100 NAO ganha desconto (P4, limite)",
                new double[]{100}, "PIX", true, 1, 100.0);

        esperaExcecao("T11", "pedido vazio (array vazio) deve ser rejeitado (P1)",
                () -> new ProcessadorPedidos()
                        .processar(new double[]{}, "PIX", false, 1));
        esperaExcecao("T12", "preco negativo deve ser rejeitado (P3)",
                () -> new ProcessadorPedidos()
                        .processar(new double[]{-10, 50}, "PIX", false, 1));
        esperaExcecao("T13", "precos null deve ser rejeitado (P7)",
                () -> new ProcessadorPedidos()
                        .processar(null, "PIX", false, 1));
        esperaExcecao("T14", "pagamento null em processar deve ser rejeitado (P8)",
                () -> new ProcessadorPedidos()
                        .processar(new double[]{10}, null, false, 1));

        testaProcessar("T15", "interacao processar + calcularAcrescimo: credito 3x",
                new double[]{100}, "CREDITO", false, 3, 108.0);

        // ---------- T16: estado entre chamadas ----------
        ProcessadorPedidos p = new ProcessadorPedidos();
        p.processar(new double[]{100}, "PIX", false, 1);   // pedido valido
        String observado;
        boolean ok;
        try {
            p.processar(null, "PIX", false, 1);            // pedido invalido
            observado = "nenhuma excecao";
            ok = false;
        } catch (IllegalArgumentException e) {
            // alem de lancar excecao, o estado anterior deve ser preservado
            observado = "IllegalArgumentException, ultimoTotal=" + p.getUltimoTotal();
            ok = igual(p.getUltimoTotal(), 100.0);
        }
        registrar("T16", "pedido invalido apos um valido: erro e estado preservado",
                "IllegalArgumentException, ultimoTotal=100", observado, ok);

        System.out.println("RESUMO: " + passou + " passou, " + falhou + " falhou");
    }
}