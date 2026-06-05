// =============================================================================
// ARQUIVO ORIGINAL — com comentários de análise (Teste de Caixa Branca)
// Pacote: login
// Classe: User
// Descrição: Implementação de autenticação com banco de dados MySQL
// =============================================================================

package login;

// ✅ Importações corretas para JDBC
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

// ⚠️ PROBLEMA 1 — NOMENCLATURA INCONSISTENTE
// A classe está em inglês (User), mas os métodos estão em português.
// O padrão deveria ser uniforme em todo o projeto.
public class User {

    // -------------------------------------------------------------------------
    // MÉTODO 1: conectarBD()
    // -------------------------------------------------------------------------
    public Connection conectarBD() {

        Connection conn = null;

        try {
            // ⚠️ PROBLEMA 2 — API LEGADA
            // Class.forName().newInstance() é desnecessário desde o JDBC 4.0 (Java 6+).
            // O driver é carregado automaticamente via Service Provider.
            Class.forName("com.mysql.Driver.Manager").newInstance();

            // ❌ PROBLEMA 3 — CREDENCIAIS HARDCODED (CRÍTICO DE SEGURANÇA)
            // Usuário "lopes" e senha "123" estão diretamente no código-fonte.
            // Qualquer pessoa com acesso ao repositório Git obtém acesso ao banco.
            // SOLUÇÃO: usar variáveis de ambiente ou arquivo de configuração externo.
            String url = "jdbc:mysql://127.0.0.1/test?user=lopes&password=123";

            conn = DriverManager.getConnection(url);

        // ❌ PROBLEMA 4 — CATCH VAZIO (exceção silenciada)
        // Se a conexão falhar, o erro é completamente ignorado.
        // conn permanece null — o que causa NullPointerException no chamador.
        // Em produção é impossível diagnosticar falhas de conexão.
        } catch (Exception e) { }

        return conn;
    } // fim conectarBD

    // ⚠️ PROBLEMA 5 — ATRIBUTOS PÚBLICOS (falta de encapsulamento)
    // "nome" e "result" deveriam ser private com getters/setters.
    // Sendo public, qualquer classe externa pode modificar o estado diretamente.
    // ⚠️ PROBLEMA 6 — POSIÇÃO DOS ATRIBUTOS
    // Atributos declarados no meio da classe (entre métodos) violam convenções Java.
    // Deveriam estar no topo, antes de qualquer método.
    public String nome = "";
    public boolean result = false;

    // -------------------------------------------------------------------------
    // MÉTODO 2: verificarUsuario()
    // -------------------------------------------------------------------------
    public boolean verificarUsuario(String login, String senha) {

        String sql = "";
        Connection conn = conectarBD();

        // ❌ PROBLEMA 7 — SQL INJECTION (CRÍTICO DE SEGURANÇA)
        // A query é montada por concatenação direta das variáveis login e senha.
        // Um atacante pode digitar: login = ' OR '1'='1
        // Isso torna a query: WHERE login = '' OR '1'='1' AND senha = '...'
        // Resultado: bypass completo da autenticação sem precisar de senha válida.
        // SOLUÇÃO: usar PreparedStatement com parâmetros (?) no lugar de concatenação.

        // ⚠️ PROBLEMA 8 — SQL FRAGMENTADA EM 3 LINHAS DESNECESSARIAMENTE
        // Poderia ser uma única String clara e legível.
        //INSTRUÇÃO SQL
        sql += "select nome from usuarios ";
        sql += "where login = " + "'" + login + "'";
        sql += " and senha = " + "'" + senha + "';";

        try {
            // ❌ PROBLEMA 9 — NULLPOINTEREXCEPTION
            // Se conectarBD() retornou null (por causa do catch vazio no método acima),
            // conn.createStatement() vai lançar NullPointerException aqui.
            // conn nunca é verificado antes do uso.
            Statement st = conn.createStatement();
            ResultSet rs = st.executeQuery(sql);

            if (rs.next()) {
                result = true;
                nome = rs.getString("nome");
            }

        // ❌ PROBLEMA 10 — SEGUNDO CATCH VAZIO
        // Erros de SQL e de execução também são silenciados aqui.
        // Falha de autenticação por erro de banco é indistinguível de senha errada.
        } catch (Exception e) {  }

        // ❌ PROBLEMA 11 — RECURSOS NÃO FECHADOS (vazamento de memória)
        // Connection, Statement e ResultSet nunca são fechados.
        // Em produção isso esgota o pool de conexões do banco e derruba a aplicação.
        // SOLUÇÃO: usar try-with-resources ou bloco finally com close().

        return result;
    } // fim verificarUsuario

} //fim da class
