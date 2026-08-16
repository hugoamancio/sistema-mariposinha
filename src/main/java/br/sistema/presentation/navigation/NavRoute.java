package br.sistema.presentation.navigation;

public enum NavRoute {
    VENDAS("Vendas", "🛒", 5),
    DEVOLUCOES("Devoluções", "↩", 0),
    ESTOQUE("Estoque", "📦", 6),
    DASHBOARD("Dashboard", "📊", 11),
    PRODUTOS("Produtos", "🏷", 5),
    CONFIGURACOES("Configurações", "⚙", 0),
    // Não há rota de Usuários: a gestão de usuários não é exposta na interface.
    // A infraestrutura de autenticação (UsuarioRepository, AuthenticationService,
    // UsuarioService, permissões e auditoria) permanece intacta e em uso.
    NOTAS_FISCAIS("Notas fiscais", "🧾", 0),
    ETIQUETAS("Etiquetas", "🏷", 0),
    AUDITORIA("Auditoria", "🕓", 0);

    private final String label;
    private final String iconName;
    private final int comingPhase;

    NavRoute(String label, String iconName, int comingPhase) {
        this.label = label;
        this.iconName = iconName;
        this.comingPhase = comingPhase;
    }

    public String label() {
        return label;
    }

    public String iconName() {
        return iconName;
    }

    public int comingPhase() {
        return comingPhase;
    }
}
