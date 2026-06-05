// =============================================================================
// ARQUIVO CORRIGIDO — todas as melhorias aplicadas (Teste de Caixa Branca)
// Pacote: login
// Classe: Usuario (nomenclatura corrigida para português, consistente com os métodos)
// Descrição: Autenticação segura com banco de dados MySQL
//
// Melhorias implementadas:
//   [1] PreparedStatement substitui concatenação → elimina SQL Injection
//   [2] Credenciais movidas para variáveis de ambiente → sem dados sensíveis no código
//   [3] try-with-resources → Connection, Statement e ResultSet fechados automaticamente
//   [4] Verificação de null em conn → elimina NullPointerException
//   [5] Atributos private com getters → encapsulamento correto
//   [6] Atributos movidos para o topo da classe → organização seguindo convenções Java
//   [7] Catch com e.printStackTrace() → exceções registradas, não silenciadas
//   [8] Javadoc completo → documentação adequada em todos os métodos e atributos
//   [9] Class.forName() removido → desnecessário no JDBC 4+
//   [10] SQL em string única → legibilidade melhorada
// =============================================================================

package login;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/**
 * Representa um usuário do sistema e gerencia a autenticação
 * com o banco de dados MySQL de forma segura.
 *
 * <p>Esta classe utiliza {@link PreparedStatement} para prevenir ataques
 * de SQL Injection e {@code try-with-resources} para garantir o fechamento
 * correto de todos os recursos de banco de dados.</p>
 *
 * <p>As credenciais de conexão são lidas de variáveis de ambiente,
 * nunca expostas diretamente no código-fonte.</p>
 *
 * @author Aluno
 * @version 2.0 (revisada — Teste de Caixa Branca)
 */
public class Usuario {

    // =========================================================================
    // ATRIBUTOS
    // Declarados no topo da classe, antes dos métodos (convenção Java).
    // Privados para garantir encapsulamento — acesso somente via getters.
    // =========================================================================

    /**
     * Nome do usuário autenticado, preenchido após login bem-sucedido.
     * Permanece vazio ("") se a autenticação falhar.
     */
    private String nome = "";

    /**
     * Resultado da última tentativa de autenticação.
     * {@code true} se o login foi bem-sucedido, {@code false} caso contrário.
     */
    private boolean result = false;

    // =========================================================================
    // GETTERS
    // =========================================================================

    /**
     * Retorna o nome do usuário autenticado.
     *
     * @return nome do usuário, ou string vazia se não autenticado
     */
    public String getNome() {
        return nome;
    }

    /**
     * Retorna o resultado da última tentativa de autenticação.
     *
     * @return {@code true} se autenticado com sucesso, {@code false} caso contrário
     */
    public boolean isResult() {
        return result;
    }

    // =========================================================================
    // MÉTODO: conectarBD()
    // =========================================================================

    /**
     * Abre e retorna uma conexão com o banco de dados MySQL.
     *
     * <p>As credenciais são lidas das variáveis de ambiente:
     * <ul>
     *   <li>{@code DB_URL}  — URL de conexão JDBC (ex: jdbc:mysql://127.0.0.1/test)</li>
     *   <li>{@code DB_USER} — nome de usuário do banco</li>
     *   <li>{@code DB_PASS} — senha do banco</li>
     * </ul>
     * </p>
     *
     * <p><b>Como configurar no IntelliJ:</b> Run → Edit Configurations →
     * Environment Variables → adicione DB_URL, DB_USER e DB_PASS.</p>
     *
     * @return {@link Connection} ativa com o banco, ou {@code null} em caso de falha
     */
    public Connection conectarBD() {

        // ✅ MELHORIA [2]: credenciais lidas de variáveis de ambiente
        // Nunca coloque user/senha diretamente no código-fonte!
        String url  = System.getenv("DB_URL");   // ex: jdbc:mysql://127.0.0.1/test
        String user = System.getenv("DB_USER");  // ex: root
        String pass = System.getenv("DB_PASS");  // ex: minhasenha

        try {
            // ✅ MELHORIA [9]: Class.forName() removido — desnecessário no JDBC 4+
            // O driver MySQL é carregado automaticamente a partir do Java 6.
            return DriverManager.getConnection(url, user, pass);

        } catch (Exception e) {
            // ✅ MELHORIA [7]: exceção registrada com stack trace completo
            // Agora é possível diagnosticar falhas de conexão em produção.
            System.err.println("[ERRO] Falha ao conectar ao banco de dados:");
            e.printStackTrace();
            return null;
        }
    }

    // =========================================================================
    // MÉTODO: verificarUsuario()
    // =========================================================================

    /**
     * Verifica se as credenciais informadas existem na tabela {@code usuarios}.
     *
     * <p>Utiliza {@link PreparedStatement} com parâmetros parametrizados ({@code ?})
     * para prevenir completamente ataques de SQL Injection.</p>
     *
     * <p>Todos os recursos de banco (Connection, PreparedStatement, ResultSet)
     * são fechados automaticamente pelo bloco {@code try-with-resources},
     * eliminando vazamento de conexões.</p>
     *
     * @param login nome de usuário informado na tela de login
     * @param senha senha informada na tela de login
     * @return {@code true} se as credenciais forem válidas, {@code false} caso contrário
     */
    public boolean verificarUsuario(String login, String senha) {

        // ✅ MELHORIA [10]: SQL em string única, clara e legível
        // ✅ MELHORIA [1]: parâmetros (?) no lugar de concatenação — elimina SQL Injection
        // Não importa o que o usuário digitar no login/senha:
        // o PreparedStatement trata os valores como dados, nunca como código SQL.
        String sql = "SELECT nome FROM usuarios WHERE login = ? AND senha = ?";

        // ✅ MELHORIA [3]: try-with-resources fecha Connection e PreparedStatement
        // automaticamente ao sair do bloco — mesmo que ocorra uma exceção.
        try (Connection conn = conectarBD()) {

            // ✅ MELHORIA [4]: verificação de null antes de usar a conexão
            // Evita NullPointerException caso conectarBD() retorne null.
            if (conn == null) {
                System.err.println("[AVISO] Conexão nula — autenticação abortada.");
                return false;
            }

            // ✅ MELHORIA [3]: PreparedStatement também fechado automaticamente
            try (PreparedStatement ps = conn.prepareStatement(sql)) {

                // Define os parâmetros de forma segura — sem concatenação de strings
                ps.setString(1, login); // substitui o primeiro ?
                ps.setString(2, senha); // substitui o segundo ?

                // ✅ MELHORIA [3]: ResultSet também fechado automaticamente
                try (ResultSet rs = ps.executeQuery()) {

                    // Se existe ao menos uma linha, o usuário foi encontrado
                    if (rs.next()) {
                        result = true;
                        nome   = rs.getString("nome");
                    }
                }
            }

        } catch (Exception e) {
            // ✅ MELHORIA [7]: exceção de SQL registrada, não silenciada
            // Permite distinguir "senha errada" de "banco fora do ar" nos logs.
            System.err.println("[ERRO] Falha ao verificar usuário:");
            e.printStackTrace();
        }

        return result;
    }

} // fim da classe Usuario


// =============================================================================
// CLASSE DE TESTE — para validar o funcionamento no IntelliJ
// (pode colocar num arquivo separado: MainTeste.java)
// =============================================================================

// package login;
//
// public class MainTeste {
//
//     public static void main(String[] args) {
//
//         Usuario u = new Usuario();
//
//         // Caminho 1: credenciais corretas (ajuste para seu banco local)
//         System.out.println("=== Teste 1: login correto ===");
//         boolean ok = u.verificarUsuario("admin", "12345");
//         System.out.println("Resultado: " + ok);
//         System.out.println("Nome: " + u.getNome());
//
//         // Caminho 2: credenciais erradas
//         System.out.println("\n=== Teste 2: login errado ===");
//         Usuario u2 = new Usuario();
//         boolean ok2 = u2.verificarUsuario("inexistente", "errada");
//         System.out.println("Resultado: " + ok2);
//
//         // Caminho 3: banco offline → verificar mensagem de erro no console
//         // (para testar: altere DB_URL para uma URL inválida nas env vars)
//     }
// }
