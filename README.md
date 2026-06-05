# Teste de Caixa Branca — Análise Estrutural de Código Java

## 1. Introdução

Esta atividade tem como objetivo realizar uma análise estrutural completa de um código-fonte Java utilizando conceitos de **Teste de Caixa Branca** (White-Box Testing). O código analisado implementa um sistema de autenticação de usuários com conexão a banco de dados MySQL, contendo a classe `User` no pacote `login`.

A análise cobre revisão estática do código, identificação de falhas estruturais e de segurança, modelagem do fluxo de execução por meio de grafo, cálculo de complexidade ciclomática, identificação de caminhos básicos e apresentação do código revisado e corrigido.

---

## 2. Análise Estática do Código

### Documentação

O código **não possui documentação adequada**. Nenhum método possui comentário Javadoc. Os atributos públicos `nome` e `result` tampouco estão documentados. A ausência de documentação dificulta a manutenção e o entendimento do código por outros desenvolvedores.

### Nomenclatura

A nomenclatura é **parcialmente adequada**. Os identificadores `verificarUsuario`, `conectarBD`, `login` e `senha` são descritivos e seguem o padrão camelCase do Java. No entanto, a classe foi nomeada `User` (em inglês) enquanto os métodos utilizam português, criando uma inconsistência no padrão de nomenclatura do projeto.

### Legibilidade e Organização

O código apresenta **problemas de organização**. Os atributos `nome` e `result` são declarados no meio da classe, entre métodos, o que prejudica a leitura. A indentação é inconsistente em alguns trechos e os blocos `catch` vazios reduzem drasticamente a rastreabilidade do sistema.

### Tratamento de Exceções

O tratamento de exceções foi implementado de forma **incorreta**. Ambos os blocos `catch` (linha 14 e linha 32) estão completamente vazios — as exceções são silenciadas. Em produção, isso torna impossível diagnosticar falhas de conexão, erros de SQL ou problemas de rede.

```java
// PROBLEMA: catch vazio silencia exceções
catch (Exception e) { }
```

### Conexões e Recursos

As conexões e recursos **não são fechados corretamente**. Os objetos `Connection`, `Statement` e `ResultSet` são criados mas nunca encerrados. Em produção, isso causa vazamento de conexões e pode esgotar o pool de conexões do banco de dados, derrubando a aplicação.

### Vulnerabilidades

O código apresenta **duas vulnerabilidades críticas**:

**1. SQL Injection (Linhas 23–25)**
A query SQL é construída por concatenação direta de strings com os parâmetros recebidos do usuário. Um atacante pode inserir `' OR '1'='1` no campo de login e contornar completamente a autenticação sem conhecer credenciais válidas.

```java
// VULNERÁVEL — concatenação direta permite SQL Injection
sql += "select nome from usuarios ";
sql += "where login = " + "'" + login + "'";
sql += " and senha = " + "'" + senha + "';";
```

**2. Credenciais hardcoded (Linha 13)**
A URL de conexão com o banco de dados contém usuário e senha diretamente no código-fonte:

```java
// VULNERÁVEL — credenciais expostas no código-fonte
String url = "jdbc:mysql://127.0.0.1/test?user=lopes&password=123";
```

Qualquer pessoa com acesso ao repositório Git obtém acesso direto ao banco de dados.

### Riscos de NullPointerException

Existe **risco real de NullPointerException** na linha 27. O método `conectarBD()` pode retornar `null` quando ocorre uma exceção (o catch na linha 14 ignora o erro e retorna `conn` que vale `null`). Na linha 27, `conn.createStatement()` é chamado sem verificar se `conn` é `null`, o que lança `NullPointerException` em tempo de execução.

### Segurança da Aplicação

Além das vulnerabilidades já citadas, o método de autenticação possui outros riscos estruturais:

- As senhas são comparadas em texto plano, sem uso de hash (bcrypt, SHA-256, etc.)
- Atributos `nome` e `result` são `public`, expondo o estado interno do objeto
- Não há mecanismo de proteção contra ataques de força bruta ou bloqueio por tentativas

### Redundâncias e Más Práticas

- A variável `sql` é inicializada com `""` e depois concatenada em três linhas separadas, podendo ser uma única string
- A variável `result` é inicializada como atributo de instância (`false`) mas serve apenas ao escopo do método
- O uso de `Class.forName(...).newInstance()` é uma abordagem legada, desnecessária com JDBC moderno

---

## 3. Grafo de Fluxo

O grafo abaixo representa o fluxo de execução do método `verificarUsuario()`, que é o método principal de autenticação da classe.

```
         ┌──────────────────┐
         │  N1 — Início     │
         │  (init sql, conn)│
         └────────┬─────────┘
                  │
         ┌────────▼─────────┐
         │  N2 — Monta SQL  │
         │  (concatenação)  │
         └────────┬─────────┘
                  │
         ┌────────▼─────────┐
         │  N3 — Executa    │
         │  executeQuery()  │
         └────────┬─────────┘
                  │
         ┌────────▼─────────┐
         │  N4 — rs.next()? │ ◄── ponto de decisão
         └──┬───────────┬───┘
      true  │           │  false
            │           │
   ┌────────▼──┐    ┌───▼──────────┐
   │ N5 — Suc. │    │ N6 — Falha   │
   │ result=T  │    │ result=false │
   └────────┬──┘    └───┬──────────┘
            │           │
         ┌──▼───────────▼──┐
         │  N7 — return    │
         │  result         │
         └─────────────────┘
```

**Nota:** existe também uma aresta implícita do bloco `try` (N2–N3) para o `catch`, representando o caminho de exceção (Caminho 3).

### Identificação dos Nós

| Nó | Descrição | Linha(s) |
|----|-----------|----------|
| N1 | Inicialização — `sql = ""`, `conn = conectarBD()` | 20–21 |
| N2 | Montagem da SQL por concatenação | 23–25 |
| N3 | Execução da query — `st.executeQuery(sql)` | 27–28 |
| N4 | Decisão — `if(rs.next())` | 29 |
| N5 | Sucesso — `result = true`, `nome = rs.getString("nome")` | 30–31 |
| N6 | Falha — `result` permanece `false` | — |
| N7 | Retorno — `return result` | 33 |

### Identificação das Arestas

| Aresta | De → Para | Tipo |
|--------|-----------|------|
| A1 | N1 → N2 | Fluxo sequencial |
| A2 | N2 → N3 | Fluxo sequencial |
| A3 | N3 → N4 | Fluxo sequencial |
| A4 | N4 → N5 | Decisão (true) |
| A5 | N4 → N6 | Decisão (false) |
| A6 | N5 → N7 | Fluxo após sucesso |
| A7 | N6 → N7 | Fluxo após falha |
| A8 | try → catch | Aresta implícita de exceção |

---

## 4. Complexidade Ciclomática

### Fórmula aplicada

```
V(G) = E − N + 2P
```

Onde:
- **E** = número de arestas do grafo
- **N** = número de nós do grafo
- **P** = número de componentes conexos (sempre 1 para um único método)

### Valores identificados

| Parâmetro | Valor |
|-----------|-------|
| E (arestas) | 8 |
| N (nós) | 7 |
| P (componentes conexos) | 1 |

### Cálculo

```
V(G) = 8 − 7 + 2(1)
V(G) = 8 − 7 + 2
V(G) = 3
```

### Resultado: V(G) = 3

A complexidade ciclomática **3** indica que existem **3 caminhos linearmente independentes** no método `verificarUsuario()`, o que determina o número mínimo de casos de teste necessários para coberta completa de todas as decisões do código.

O valor 3 é considerado baixo (a escala de risco classifica ≤ 10 como simples e bem estruturado). No entanto, a baixa complexidade estrutural não implica ausência de problemas — as vulnerabilidades de segurança presentes são graves independentemente da métrica ciclomática.

---

## 5. Caminhos Básicos

Com V(G) = 3, existem exatamente **3 caminhos básicos independentes**.

---

### Caminho 1 — Autenticação bem-sucedida

**Nós percorridos:** `N1 → N2 → N3 → N4 (true) → N5 → N7`

**Descrição:** O usuário informa login e senha corretos. A query SQL é montada, executada e retorna ao menos um registro. `rs.next()` retorna `true`, fazendo com que `result` seja definido como `true` e o campo `nome` seja preenchido com o valor recuperado do banco.

**Resultado esperado:** método retorna `true`, atributo `nome` contém o nome do usuário.

**Caso de teste sugerido:**
- Pré-condição: usuário "admin" com senha "12345" cadastrado na tabela `usuarios`
- Entrada: `login = "admin"`, `senha = "12345"`
- Saída esperada: `true`

---

### Caminho 2 — Autenticação falha (usuário não encontrado)

**Nós percorridos:** `N1 → N2 → N3 → N4 (false) → N6 → N7`

**Descrição:** O usuário informa login ou senha incorretos. A query é executada mas não retorna registros. `rs.next()` retorna `false`, o bloco `if` não é executado, e `result` permanece `false`.

**Resultado esperado:** método retorna `false`, atributo `nome` permanece vazio (`""`).

**Caso de teste sugerido:**
- Pré-condição: usuário "inexistente" não está cadastrado
- Entrada: `login = "inexistente"`, `senha = "qualquercoisa"`
- Saída esperada: `false`

---

### Caminho 3 — Falha por exceção (catch silencioso)

**Nós percorridos:** `N1 → N2 → N3 → (Exception lançada) → catch → N7`

**Descrição:** Ocorre uma exceção durante a execução (banco indisponível, credenciais de conexão inválidas, SQL mal-formada). O bloco `catch` captura a exceção mas a ignora completamente. A execução segue para o `return result`, retornando `false` sem nenhuma indicação de erro.

**Resultado esperado:** método retorna `false` silenciosamente, sem propagar ou registrar o erro.

**Caso de teste sugerido:**
- Pré-condição: banco de dados offline ou URL de conexão inválida
- Entrada: `login = "admin"`, `senha = "12345"`
- Saída esperada: `false` (com bug: exceção não registrada)

> **Observação:** este caminho expõe o bug crítico do catch vazio — a aplicação falha silenciosamente, tornando impossível distinguir "senha errada" de "banco caído".

---

## 6. Melhorias Implementadas

O código foi revisado e reescrito corrigindo todos os problemas identificados na análise estática:

| # | Problema original | Melhoria aplicada |
|---|-------------------|-------------------|
| 1 | SQL Injection por concatenação | Substituído por `PreparedStatement` com parâmetros (`?`) |
| 2 | Credenciais hardcoded | Movidas para variáveis de ambiente (`DB_URL`, `DB_USER`, `DB_PASS`) |
| 3 | Recursos não fechados | Substituído por `try-with-resources` (fecha automaticamente) |
| 4 | NullPointerException em `conn` | Adicionada verificação `if (conn == null) return false` |
| 5 | Atributos `public` sem encapsulamento | Alterados para `private` com getters (`getNome()`, `isResult()`) |
| 6 | Catch vazio silenciando exceções | Adicionado `e.printStackTrace()` para registro do erro |
| 7 | Ausência de Javadoc | Adicionada documentação completa em todos os métodos e atributos |

### Código revisado

```java
/**
 * Representa um usuário do sistema de autenticação.
 * @author Aluno — Teste de Caixa Branca
 */
package login;

import java.sql.*;

public class User {

    /** Nome do usuário autenticado, preenchido após login bem-sucedido. */
    private String nome = "";

    /** Resultado da última tentativa de autenticação. */
    private boolean result = false;

    public String getNome()   { return nome; }
    public boolean isResult() { return result; }

    /**
     * Abre uma conexão com o banco de dados usando variáveis de ambiente.
     * As credenciais nunca devem ser inseridas diretamente no código-fonte.
     *
     * @return Connection ativa, ou null se a conexão falhar
     */
    public Connection conectarBD() {
        String url  = System.getenv("DB_URL");    // ex: jdbc:mysql://127.0.0.1/test
        String user = System.getenv("DB_USER");
        String pass = System.getenv("DB_PASS");
        try {
            Class.forName("com.mysql.Driver.Manager").newInstance();
            return DriverManager.getConnection(url, user, pass);
        } catch (Exception e) {
            e.printStackTrace();  // registra o erro — não silencia
            return null;
        }
    }

    /**
     * Verifica se as credenciais informadas existem na tabela usuarios.
     * Utiliza PreparedStatement para prevenir ataques de SQL Injection.
     *
     * @param login nome de usuário informado
     * @param senha senha informada (idealmente comparar com hash bcrypt)
     * @return true se autenticado com sucesso, false caso contrário
     */
    public boolean verificarUsuario(String login, String senha) {
        String sql = "SELECT nome FROM usuarios WHERE login = ? AND senha = ?";

        try (Connection conn = conectarBD();
             PreparedStatement ps = conn != null ? conn.prepareStatement(sql) : null) {

            if (conn == null || ps == null) return false;  // guarda contra NPE

            ps.setString(1, login);
            ps.setString(2, senha);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    result = true;
                    nome   = rs.getString("nome");
                }
            }
        } catch (Exception e) {
            e.printStackTrace();  // registra a exceção para diagnóstico
        }
        return result;
    }

} // fim da classe
```

---

## 7. Conclusão

### Importância do Teste Estrutural

O Teste de Caixa Branca demonstrou ser essencial para identificar falhas que testes funcionais tradicionais raramente detectariam. A análise do fluxo interno do código revelou vulnerabilidades críticas de segurança (SQL Injection e credenciais expostas) que não seriam percebidas apenas testando entradas e saídas.

### Dificuldades Encontradas

A principal dificuldade foi a identificação e contagem correta das arestas do grafo de fluxo, especialmente a aresta implícita gerada pelo bloco `try-catch`. Outro ponto de atenção foi distinguir os caminhos linearmente independentes dos caminhos redundantes, garantindo que o número de caminhos básicos coincidisse exatamente com o valor de V(G).

### Impacto da Revisão de Código

A revisão transformou um código funcional, porém vulnerável e frágil, em uma implementação mais segura e manutenível. A simples substituição de concatenação de strings por `PreparedStatement` eliminou a vulnerabilidade de SQL Injection. O uso de `try-with-resources` resolveu o vazamento de recursos sem adicionar complexidade ao código.

### Importância da Qualidade de Software

Esta atividade reforça que qualidade de software vai além da funcionalidade. Um código que "funciona" pode ainda assim comprometer dados de usuários, derrubar servidores por vazamento de recursos ou tornar o sistema impossível de manter. Práticas como revisão estática, análise de cobertura de caminhos e aplicação de métricas de complexidade são ferramentas fundamentais para garantir software confiável, seguro e sustentável a longo prazo.
