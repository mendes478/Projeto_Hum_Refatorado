---
lang: pt-BR
numbersections: true
linestretch: 1.15
colorlinks: true
linkcolor: black
urlcolor: black
header-includes:
  - |
    \usepackage{tikz}
    \usetikzlibrary{shapes.multipart,arrows.meta,positioning}
    \usepackage{float}
    \usepackage{etoolbox}
    \usepackage{needspace}
    \AtBeginDocument{\fvset{fontsize=\footnotesize,samepage=true}\setlength{\extrarowheight}{1.5pt}}
    \AtBeginEnvironment{longtable}{\footnotesize}
    \tikzset{
      classe/.style={rectangle split, rectangle split parts=2, draw, font=\scriptsize, align=left, inner sep=4pt},
      simples/.style={draw, font=\scriptsize, align=center, inner sep=5pt},
      camada/.style={draw, font=\scriptsize, align=center, minimum width=6.4cm, minimum height=0.85cm},
      usa/.style={-{Straight Barb[length=4pt]}, dashed},
      tem/.style={-{Straight Barb[length=4pt]}},
      realiza/.style={-{Triangle[open,length=6pt,width=6pt]}, dashed}
    }
---

\begin{titlepage}
\centering
{\large UNIVERSIDADE ESTADUAL DE MARINGÁ\par}
Centro de Tecnologia\par
Departamento de Informática\par
\vspace{0.6cm}
9793/02 -- Construção de Software\par
\vspace{4.2cm}
{\LARGE\bfseries Refatoração, boas práticas e padrões de projeto no HUM Comunicação\par}
\vspace{3.2cm}
\begin{tabular}{ll}
\textbf{Integrantes} & \textbf{RA}\\[4pt]
Daniel Augusto Canhe & \rule{2.8cm}{0.4pt}\\[4pt]
Ideraldo Luis Trentini Júnior & \rule{2.8cm}{0.4pt}\\[4pt]
Jennifer Caroline Karoleski Borges & \rule{2.8cm}{0.4pt}\\[4pt]
Kawã Gabriel Mendes da Silva & \rule{2.8cm}{0.4pt}\\[4pt]
Paulo Guilherme Schnaufer & \rule{2.8cm}{0.4pt}\\
\end{tabular}
\vfill
Maringá\par
Dezembro de 2026\par
\end{titlepage}

\tableofcontents
\newpage

# O projeto

O HUM Comunicação é o sistema de comunicação interna do Hospital Universitário Regional de Maringá. Antes dele, o Setor de Comunicação mandava as notícias por e-mail para as diretorias, que repassavam aos colaboradores. Não dava para saber quantas pessoas recebiam, e de 12% a 34% dos responsáveis por repassar ignoravam as mensagens.

Com o sistema, o setor importa a lista de contatos, escolhe o público, envia a newsletter por e-mail (Brevo) ou WhatsApp (InChats) e acompanha aberturas e cliques. Ele é escrito em Java 11, com telas em ZK, Hibernate e banco DB2.

Para este trabalho escolhemos cinco funcionalidades do documento de requisitos:

| Requisito | Funcionalidade | O que faz |
|:---|:-------|:------------------|
| B1 | Importação de contatos | Lê uma lista em CSV ou Excel, valida cada linha e grava os contatos. As linhas com erro voltam em uma planilha. |
| B3 | Disparo multicanal | Envia a campanha por e-mail e WhatsApp. Cada pessoa recebe por um canal só. |
| B4 | Agendamento | Dispara a campanha na data e hora marcadas. |
| B5 | Métricas | Mostra entregas, aberturas, cliques e o horário de maior acesso. |
| B7 | Relatórios | Exporta as métricas em PDF ou Excel. |

: Funcionalidades escolhidas

As cinco dependiam de cinco classes da camada de serviço: `ContatoService`, `Planilha`, `Disparo`, `Metricas` e `Relatorio`. Juntas tinham 1.465 linhas de código, cerca de um quarto do sistema.

# Processo

Refatorar é mudar a estrutura sem mudar o comportamento, então a primeira pergunta foi como saber se algo quebrou. O projeto já tinha 193 testes automatizados, incluindo os do trabalho de testes, e todos passavam antes da primeira alteração.

O trabalho seguiu esta ordem:

1. medir o código original e localizar os problemas;
2. refatorar uma funcionalidade por vez, atualizando as telas e os testes que usavam as classes alteradas;
3. rodar a suíte inteira de novo, com seis testes a mais para as interfaces criadas;
4. comparar a saída das duas versões para as mesmas entradas;
5. medir outra vez.

Nos testes antigos só mudaram os nomes das classes e dos métodos chamados. Nenhum valor esperado foi alterado.

A comparação do passo 4 existe porque os testes não verificam cada caractere de uma mensagem. Geramos nas duas versões o HTML e o texto de 72 combinações de campanha, importamos as mesmas listas (com erros, CPF repetido, separadores e codificações diferentes) e exportamos os mesmos relatórios. Foram 2.417 linhas de saída. As únicas diferenças vieram do relógio: a primeira execução registrou os cliques às 13h e a segunda, às 14h.

# Code smells encontrados

Usamos como alerta métodos com mais de 30 linhas ou com complexidade ciclomática acima de 10. Nas cinco classes, onze métodos passavam do primeiro limite e seis, do segundo. A tabela reúne o que encontramos na leitura do código.

| Smell | Onde estava | Por que atrapalhava | Técnica usada |
|:-----|:---------|:---------|:------|
| Classe grande | `Metricas` (423 linhas), `Disparo` (325) | `Disparo` cuidava do agendador, do envio, das mensagens de teste, dos links e do texto de cada canal. | Extração de classe |
| Método longo | `Disparo.executar` (69 linhas), `Relatorio.pdf` (68), `ContatoService.importar` (62) | Era preciso ler tudo para mudar uma etapa. | Extração de método |
| Condicionais demais | `Metricas.aplicarFalhas` (complexidade 26), `Planilha.adicionar` (19) | Muitos caminhos para testar no mesmo método. | Extração de método e de classe |
| Código duplicado | Validação do destino nos três envios de teste; criação do evento de clique em dois métodos; estilo e tamanho das tabelas do PDF | Uma correção tinha que ser repetida. | Extração de método |
| Feature envy | `Metricas.calcular` | Alterava um a um os campos de outra classe, `Resumo`. | Movimentação de método |
| Obsessão por tipos primitivos | `String[][]` para os tipos de evento, `String[]` para os indicadores, texto para as colunas da planilha | Nada impedia trocar a posição ou errar o nome. | Troca por enum ou classe |
| Objeto mutável exposto | `ContatoService.Importacao`, com sete atributos públicos | Qualquer classe podia alterar o resultado da importação. | Encapsulamento dos atributos |
| Nome enganoso | `chave` (era o CPF), `semSinais`, `SAIU`, `ignorados` | O nome não dizia o que o dado era. | Renomeação |

: Code smells mapeados

# Refatorações por funcionalidade

Nos diagramas, a seta tracejada com triângulo indica que a classe implementa a interface, e as demais indicam uso. Mostramos só o que importa para cada mudança.

## Importação de contatos

`Planilha` lia o arquivo, entendia as colunas, validava as linhas e ainda montava o Excel das recusadas. A gravação no banco ficava em um único método de `ContatoService`.

\begin{figure}[H]
\centering
\begin{tikzpicture}
\node[classe] (cs) {\textbf{ContatoService}\nodepart{two}importar() : Importacao\\(e os demais métodos de contatos)};
\node[classe, right=2.2cm of cs] (pl) {\textbf{Planilha}\nodepart{two}ler()\\lerExcel(), lerCsv(), dividir()\\interpretar(), adicionar()\\recusadasExcel()};
\draw[usa] (cs) -- (pl);
\end{tikzpicture}
\caption{Importação antes}
\end{figure}

\begin{figure}[H]
\centering
\begin{tikzpicture}
\node[simples] (cs) {\textbf{ContatoService}};
\node[classe, right=1.1cm of cs] (ic) {\textbf{ImportacaoContatos}\nodepart{two}executar()};
\node[classe, right=1.1cm of ic] (ri) {\textbf{ResultadoImportacao}\nodepart{two}getNovos(), getRecusados()\\getMensagem()};
\node[classe, below=1.1cm of ic] (pl) {\textbf{Planilha}\nodepart{two}ler()\\getLinhas(), getRecusadas()};
\node[simples, right=1.1cm of pl] (pr) {\textbf{PlanilhaRecusadas}};
\node[simples, left=1.1cm of pl] (co) {$\ll$enum$\gg$\\\textbf{ColunaPlanilha}};
\node[classe, below=1cm of pl] (lt) {$\ll$interface$\gg$ \textbf{LeitorTabela}\nodepart{two}ler(conteudo)\\para(conteudo, nome)};
\node[simples, left=1.4cm of lt] (csv) {\textbf{LeitorCsv}};
\node[simples, right=1.4cm of lt] (xls) {\textbf{LeitorExcel}};
\draw[usa] (cs) -- (ic);
\draw[tem] (ic) -- (ri);
\draw[tem] (ic) -- (pl);
\draw[usa] (pl) -- (pr);
\draw[usa] (pl) -- (co);
\draw[usa] (pl) -- (lt);
\draw[realiza] (csv) -- (lt);
\draw[realiza] (xls) -- (lt);
\end{tikzpicture}
\caption{Importação depois}
\end{figure}

A principal técnica foi a extração de classe. A leitura do arquivo virou `LeitorTabela`, com uma implementação para CSV e outra para Excel. A gravação virou `ImportacaoContatos`, que representa uma execução: os dados que antes eram variáveis locais de um método de 62 linhas passaram a ser atributos, e isso permitiu dividir o método sem criar listas longas de parâmetros. O trecho que cria um segmento novo mostra a diferença. Antes, no meio do laço:

```java
for (String nome : linha.segmentos) {
    Segmento s = segmentos.get(nome.toLowerCase(Locale.ROOT));
    if (s == null) {
        s = new Segmento(null, nome);
        em.persist(s);
        segmentos.put(nome.toLowerCase(Locale.ROOT), s);
        r.segmentosCriados++;
    }
    contato.adicionarSegmento(s);
}
```

Depois, o laço ficou com uma linha e a criação ganhou um método com nome:

```java
linha.segmentos.forEach(nome -> contato.adicionarSegmento(segmento(em, nome)));

private Segmento segmento(EntityManager em, String nome) {
    return segmentosPorNome.computeIfAbsent(chave(nome), k -> {
        Segmento novo = new Segmento(null, nome);
        em.persist(novo);
        resultado.contarSegmentoCriado();
        return novo;
    });
}
```

As colunas, que eram textos como `"cpf"` e `"email"`, viraram o enum `ColunaPlanilha`. Ele guarda também os nomes que cada coluna pode ter nas listas, como "lotação" ou "curso" para segmento.

Ao separar a escolha do leitor, encontramos um defeito. O código olhava os dois primeiros bytes para reconhecer um Excel sem conferir o tamanho do arquivo, e um arquivo com um único byte `P` causava `ArrayIndexOutOfBoundsException`. Corrigimos e criamos um teste. É a única mudança de comportamento deste trabalho.

## Disparo multicanal

`Disparo` concentrava cinco assuntos. Para montar as mensagens, `executar` tinha um `if` por canal, com uma lista separada para cada um.

\begin{figure}[H]
\centering
\begin{tikzpicture}
\node[classe] (d) {\textbf{Disparo}\nodepart{two}iniciar(), parar(), dispararAgora()\\disparar(), executar(), concluir()\\enviarTeste(), enviarTesteEmail(), enviarTesteWhatsapp()\\linkDescadastro(), linkRastreado(), linkNewsletter()\\emailHtml(), emailTexto(), whatsapp(), textoWhatsapp()};
\node[simples, right=1.6cm of d] (c) {\textbf{Config}};
\node[simples, above=0.6cm of c] (m) {\textbf{Metricas}};
\node[simples, below=0.6cm of c] (n) {\textbf{NewsletterWeb}};
\draw[usa, {Straight Barb[length=4pt]}-{Straight Barb[length=4pt]}] (d.east) -- (m.west);
\draw[usa] (d.east) -- (c.west);
\draw[usa, {Straight Barb[length=4pt]}-{Straight Barb[length=4pt]}] (d.east) -- (n.west);
\end{tikzpicture}
\caption{Disparo e agendamento antes}
\end{figure}

\begin{figure}[H]
\centering
\begin{tikzpicture}
\node[classe] (d) {\textbf{Disparo}\nodepart{two}disparar()};
\node[classe, left=1.5cm of d] (a) {\textbf{Agendador}\nodepart{two}iniciar(), parar()\\dispararAgora()};
\node[classe, right=1.5cm of d] (ce) {$\ll$interface$\gg$ \textbf{CanalEnvio}\nodepart{two}enviar(mensagens, tag)};
\node[classe, below=1.1cm of d] (mm) {$\ll$interface$\gg$ \textbf{MontadorMensagem}\nodepart{two}montar(campanha, envio, contato)};
\node[simples, below left=1cm and -0.9cm of mm] (me) {\textbf{MontadorEmail}};
\node[simples, below right=1cm and -0.9cm of mm] (mw) {\textbf{MontadorWhatsapp}};
\node[simples, below=2.7cm of mm] (cc) {\textbf{ConteudoCampanha}\\\textbf{LinksPublicos}};
\node[simples, above=0.9cm of ce] (et) {\textbf{EnvioTeste}};
\node[simples, below=1cm of ce, xshift=-0.2cm] (br) {\textbf{Brevo}};
\node[simples, right=0.25cm of br] (ich) {\textbf{InChats}};
\node[simples, right=0.25cm of ich] (si) {\textbf{Simulado}};
\draw[usa] (a) -- (d);
\draw[usa] (d) -- (ce);
\draw[tem] (d) -- (mm);
\draw[usa] (et) -- (ce);
\draw[realiza] (me) -- (mm);
\draw[realiza] (mw) -- (mm);
\draw[usa] (me) -- (cc);
\draw[usa] (mw) -- (cc);
\draw[realiza] (br) -- (ce);
\draw[realiza] (ich) -- (ce);
\draw[realiza] (si) -- (ce);
\end{tikzpicture}
\caption{Disparo e agendamento depois}
\end{figure}

Movemos a montagem das mensagens para uma classe por canal e extraímos métodos de `executar`, que passou de 69 para 15 linhas. Este é o trecho depois da checagem de que há destinatários:

```java
List<Envio> envios = CampanhaDAO.salvarEnvios(plano.getEnvios());
List<CanalEnvio.Resultado> resultados =
        enviar(montarMensagens(campanha, envios, contatos), campanha.getTag());
registrarResultados(envios, resultados);
CampanhaDAO.salvarEnvios(envios);
encerrar(campanha, resultados);
```

O `if` por canal virou uma consulta a um mapa:

```java
CanalEnvio.Mensagem mensagem = MONTADORES.get(envio.getCanal())
        .montar(campanha, envio, porCpf.get(envio.getCpf()));
```

Os três envios de teste foram para `EnvioTeste`, com uma só validação de destino. `LinksPublicos` ficou com os endereços que vão nas mensagens, usados também por `NewsletterWeb` e pela tela de campanha, que antes precisavam chamar `Disparo` só para montar um link.

## Agendamento

O agendador foi extraído de `Disparo` para a classe `Agendador`, que aparece na figura anterior. Ela decide quando as tarefas rodam: verifica as campanhas vencidas a cada minuto e busca as métricas a cada dez. `Disparo` não sabe mais se foi chamado pelo relógio ou pelo botão "Enviar agora".

É a menor das cinco mudanças. O código é quase o mesmo, em outro lugar, e o atributo `agendador` passou a se chamar `executor`, porque a classe já tem o primeiro nome.

## Métricas

`Metricas` buscava eventos no Brevo, decidia quais e-mails falharam, calculava os totais e preparava os gráficos. Os tipos de evento ficavam em uma matriz de textos.

\begin{figure}[H]
\centering
\begin{tikzpicture}
\node[classe] (m) {\textbf{Metricas}\nodepart{two}sincronizarBrevo(), aplicarFalhas()\\registrarClique(), registrarVisitaNewsletter()\\calcular(), resumoDaCampanha(), resumoDoPeriodo()\\classes internas: Resumo, Falha, Barra, LinhaMapa, LinkClicado};
\node[classe, right=1.6cm of m] (b) {\textbf{Brevo}\nodepart{two}enviar()\\eventos(String tipo, ...)};
\draw[usa] (m) -- (b);
\end{tikzpicture}
\caption{Métricas antes}
\end{figure}

\begin{figure}[H]
\centering
\begin{tikzpicture}
\node[classe] (s) {\textbf{SincronizacaoEventos}\nodepart{two}sincronizar()};
\node[classe, right=1.5cm of s] (f) {$\ll$interface$\gg$ \textbf{FonteEventos}\nodepart{two}isConfigurado()\\eventos(TipoEvento, ...)};
\node[simples, right=1.1cm of f] (b) {\textbf{Brevo}};
\node[simples, below=0.9cm of s] (i) {\textbf{IndiceFalhas}};
\node[simples, right=1.5cm of i] (fe) {\textbf{FalhaEntrega}};
\node[classe, below=0.9cm of i] (m) {\textbf{Metricas}\nodepart{two}registrarClique()\\resumoDaCampanha()\\resumoDoPeriodo()};
\node[classe, right=1.5cm of m] (r) {\textbf{ResumoMetricas}\nodepart{two}registrar(evento)\\getTaxaAbertura(), getLinks()\\getMapaCalor()};
\draw[tem] (s) -- (f);
\draw[realiza] (b) -- (f);
\draw[usa] (s) -- (i);
\draw[tem] (i) -- (fe);
\draw[usa] (m) -- (r);
\end{tikzpicture}
\caption{Métricas depois}
\end{figure}

Dividimos a classe em três partes: `SincronizacaoEventos` conversa com o provedor, `ResumoMetricas` faz as contas e `Metricas` faz as consultas e registra os cliques.

O *feature envy* foi resolvido com movimentação de método. O laço que somava aberturas e cliques nos campos de `Resumo` foi para dentro de `ResumoMetricas`, no método `registrar`. Em `Metricas` sobrou:

```java
CampanhaDAO.eventos(ids, de, ate).forEach(r::registrar);
```

Com isso, os contadores de eventos ficaram privados.

`aplicarFalhas` era o método mais complexo do grupo. Parte das condições servia para achar a falha de um envio, pelo identificador da mensagem ou pelo endereço, e foi para `IndiceFalhas`. A complexidade caiu de 26 para 11. Ainda está um ponto acima do nosso limite, mas as condições que restaram decidem a nova situação do envio, e achamos mais claro mantê-las juntas.

Um cuidado foi preservar a chave que evita gravar o mesmo evento duas vezes. Ela é calculada a partir do nome do tipo (`ENTREGUE`, `ABERTURA`, `CLIQUE`). Se a troca dos textos pelo enum mudasse esses nomes, os eventos já salvos entrariam de novo no banco.

## Relatórios

`Relatorio` tinha um método estático para cada formato, e a tela repetia a chamada com o tipo e a extensão do arquivo.

\begin{figure}[H]
\centering
\begin{tikzpicture}
\node[classe] (v) {\textbf{RelatoriosVM}\nodepart{two}exportarPdf()\\exportarExcel()};
\node[classe, right=2cm of v] (r) {\textbf{Relatorio}\nodepart{two}pdf(), excel()\\nomeArquivo()\\indicadores() : List$<$String[]$>$};
\draw[usa] (v) -- (r);
\end{tikzpicture}
\caption{Relatórios antes}
\end{figure}

\begin{figure}[H]
\centering
\begin{tikzpicture}
\node[classe] (v) {\textbf{RelatoriosVM}\nodepart{two}exportar(exportador)};
\node[classe, right=1.3cm of v] (e) {$\ll$interface$\gg$ \textbf{ExportadorRelatorio}\nodepart{two}gerar(dados)\\getTipoConteudo(), getExtensao()\\nomeArquivo(dados)};
\node[classe, right=1.3cm of e] (d) {\textbf{DadosRelatorio}\nodepart{two}getTitulo()\\getIndicadores()};
\node[simples, below=0.9cm of e, xshift=-1.7cm] (p) {\textbf{RelatorioPdf}};
\node[simples, below=0.9cm of e, xshift=1.7cm] (x) {\textbf{RelatorioExcel}};
\node[simples, below=0.9cm of d] (i) {\textbf{Indicador}};
\draw[usa] (v) -- (e);
\draw[usa] (e) -- (d);
\draw[realiza] (p) -- (e);
\draw[realiza] (x) -- (e);
\draw[tem] (d) -- (i);
\end{tikzpicture}
\caption{Relatórios depois}
\end{figure}

O conteúdo, igual nos dois formatos, ficou em `DadosRelatorio`. Cada formato virou uma classe, e a tela ganhou um método que serve para qualquer um deles:

```java
private void exportar(ExportadorRelatorio exportador) {
    DadosRelatorio dados = new DadosRelatorio(campanha, resumo);
    Filedownload.save(exportador.gerar(dados), exportador.getTipoConteudo(),
            exportador.nomeArquivo(dados));
}
```

Dentro do PDF, a extração de métodos separou as tabelas de indicadores, de horários e de links. O par `String[]`, em que a posição 0 era o nome e a 1 era o valor, virou a classe `Indicador`.

# Princípios SOLID

**Responsabilidade única.** Guiou a maior parte das extrações. O teste que usamos foi perguntar por quais motivos a classe mudaria. `Disparo` mudava se o intervalo do agendador, o texto do WhatsApp ou o registro de falhas mudasse. Hoje cada um desses motivos leva a uma classe diferente.

**Aberto/fechado.** Um relatório em CSV, por exemplo, pede uma classe nova que implemente `ExportadorRelatorio` e um botão na tela, sem alterar o PDF e o Excel. No disparo o ganho é parcial: um terceiro canal teria seu próprio `MontadorMensagem`, mas ainda seria preciso incluir o valor no enum `Canal`, registrar o montador no mapa, ajustar `Config.canal` e rever a regra que escolhe um canal por pessoa.

**Substituição de Liskov.** O código que usa uma interface não pode depender de qual implementação recebeu. Um dos testes novos roda as mesmas verificações sobre `RelatorioPdf` e `RelatorioExcel`, inclusive com um período sem nenhuma campanha. No envio isso já acontecia: sem chave configurada, `Simulado` entra no lugar do Brevo e o disparo segue igual.

**Segregação de interfaces.** O Brevo envia mensagens e informa aberturas e cliques. Na nossa integração, a InChats só envia. Por isso a consulta de eventos ficou em uma interface própria, `FonteEventos`, e não em `CanalEnvio`. O Brevo implementa as duas, e a InChats não precisa de um método vazio.

**Inversão de dependências.** A sincronização usava diretamente a classe `Brevo`. Agora recebe uma `FonteEventos` pelo construtor:

```java
public SincronizacaoEventos(FonteEventos fonte) {
    this.fonte = fonte;
}
```

No teste, passamos uma fonte em memória, sem simular respostas HTTP. Há também um construtor sem parâmetros, que busca o Brevo em `Config`, para as telas não precisarem montar o objeto. O princípio não vale para o sistema todo: os serviços ainda chamam os DAOs por métodos estáticos, como explicamos na seção 10.


\needspace{16\baselineskip}

# Padrões de projeto

| Padrão | Tipo | Onde está | Problema que resolve |
|:---|:---|:------|:-------|
| Strategy | Comportamental | `MontadorMensagem`, `ExportadorRelatorio`, `LeitorTabela` | A mesma tarefa com algoritmos diferentes por canal, formato ou tipo de arquivo |
| Fábrica | Criacional | `LeitorTabela.para`, `Config.canal` | Quem usa não precisa saber qual classe concreta criar |
| Adaptador | Estrutural | `Brevo`, `InChats` | APIs externas diferentes atrás da interface `CanalEnvio` |
| Fachada | Estrutural | `ContatoService.importar` | A tela faz uma chamada e não conhece as classes da importação |

: Padrões usados

O Strategy aparece três vezes porque o mesmo problema aparecia três vezes: um `if` ou um par de métodos escolhendo entre variações. A fábrica é a versão simples, um método estático que devolve a interface, sem a hierarquia de criadores do Factory Method:

```java
static LeitorTabela para(byte[] conteudo, String nomeArquivo) {
    String nome = nomeArquivo == null ? "" : nomeArquivo.toLowerCase(Locale.ROOT);
    boolean excel = nome.endsWith(".xlsx") || nome.endsWith(".xls")
            || comecaComoZip(conteudo);
    return excel ? new LeitorExcel() : new LeitorCsv();
}
```

O adaptador já existia e foi mantido.

Dois padrões foram descartados. O Template Method serviria para os relatórios se PDF e Excel tivessem os mesmos passos, mas um escreve um documento contínuo e o outro, abas. O que eles têm em comum são os dados, e para isso bastou `DadosRelatorio`. O Observador poderia avisar o fim de um disparo, só que hoje o único interessado é a lista de notificações, e uma chamada direta resolve.

# Arquitetura MVC

O ZK usa MVVM, uma variação do MVC. A separação entre interface, regras e dados é a mesma. A diferença está no papel do controlador: a ViewModel não manipula os componentes da tela. Ela expõe propriedades e comandos, e o ZK faz a ligação com o arquivo `.zul`.

| MVC | No projeto | Exemplo em Relatórios |
|:---|:------|:-----|
| View | Arquivos `.zul` | `relatorios.zul` |
| Controller | Pacote `viewmodel` | `RelatoriosVM` |
| Model | Pacotes `service`, `dao` e `model` | `Metricas`, `CampanhaDAO`, `Campanha` |

: Correspondência entre MVC e as camadas do sistema

\begin{figure}[H]
\centering
\begin{tikzpicture}[node distance=0.45cm]
\node[font=\small\bfseries] (ta) {Antes};
\node[camada, below=0.2cm of ta] (a1) {View: arquivos .zul};
\node[camada, below=of a1] (a2) {viewmodel};
\node[camada, below=of a2, minimum height=1.9cm] (a3) {\textbf{service}\\todas as classes no mesmo pacote};
\node[camada, below=of a3] (a4) {dao e integracao};
\node[camada, below=of a4] (a5) {DB2, Brevo e InChats};
\node[font=\small\bfseries, right=6.2cm of ta] (tb) {Depois};
\node[camada, below=0.2cm of tb] (b1) {View: arquivos .zul};
\node[camada, below=of b1] (b2) {viewmodel};
\node[camada, below=of b2, minimum height=1.9cm] (b3) {\textbf{service}\\[2pt]importacao \quad mensagem \quad relatorio\\(subpacotes)};
\node[camada, below=of b3] (b4) {dao e integracao (com FonteEventos)};
\node[camada, below=of b4] (b5) {DB2, Brevo e InChats};
\foreach \x/\y in {a1/a2,a2/a3,a3/a4,a4/a5,b1/b2,b2/b3,b3/b4,b4/b5} \draw[tem] (\x) -- (\y);
\end{tikzpicture}
\caption{Arquitetura em camadas antes e depois}
\end{figure}

As camadas já existiam e não mudaram. A refatoração organizou a de serviço, que ganhou três subpacotes. Nenhum arquivo `.zul` e nenhuma tabela do banco foi alterada, sinal de que a separação funcionava: a mudança nas regras parou nas ViewModels, que passaram a chamar as classes novas.

# Nomenclatura e boas práticas

O projeto segue as convenções de Java: `PascalCase` em classes, `camelCase` em métodos e atributos e `MAIUSCULAS_COM_SUBLINHADO` em constantes. No banco, tabelas e colunas usam maiúsculas com sublinhado e um prefixo que indica o tipo do dado, como `NM_DESTINATARIO` e `ID_CAMPANHA`. O código é em português, a língua dos requisitos.

\needspace{15\baselineskip}

Estas são algumas das renomeações:

| Antes | Depois | Motivo |
|:-----|:-----|:------|
| `Linha.chave` | `Linha.cpf` | O valor é sempre o CPF |
| `semSinais` | `normalizarMessageId` | Diz qual dado é tratado |
| `SAIU` | `STATUS_QUE_SAIRAM` | É uma lista de situações |
| `ignorados` | `recusados` | É a palavra usada na tela e nos requisitos |
| `textoWhatsapp` | `textoSimples` | O e-mail também usa esse texto |
| `sincronizarBrevo` | `sincronizar` | Não depende mais do Brevo |

: Renomeações

Outras práticas adotadas nas classes alteradas:

- números soltos viraram constantes, como `MAXIMO_AVISOS` e `DIAS_CONSULTADOS`;
- métodos que fazem algo têm verbo no nome (`registrarResultados`, `encerrar`), e os que só devolvem um valor têm substantivo (`primeiroErro`, `tabelaLinks`);
- `ResultadoImportacao` só pode ser alterado pelo pacote da importação;
- comentários explicam o motivo de uma decisão, não o que a linha faz.

# Métricas e ganhos

Medimos as duas versões com um programa nosso, `MedirCodigo.java`, que usa o analisador do próprio compilador Java e está no repositório. As linhas de código não incluem linhas vazias, comentários e importações. O acoplamento é o número de outras classes do projeto citadas no arquivo.

| Métrica | Antes | Depois |
|:-------------|---:|---:|
| Arquivos | 5 | 28 |
| Linhas de código | 1.465 | 1.801 |
| Média de linhas por arquivo | 293 | 64 |
| Maior arquivo, em linhas | 423 | 222 |
| Média de linhas por método | 9,9 | 6,4 |
| Métodos com mais de 30 linhas | 11 | 0 |
| Métodos com complexidade acima de 10 | 6 | 1 |
| Maior complexidade de um método | 26 | 11 |
| Complexidade média por método | 3,1 | 2,1 |
| Acoplamento médio por arquivo | 7,2 | 4,3 |
| Testes automatizados | 193 | 199 |

: Métricas das classes refatoradas

\needspace{13\baselineskip}

| Método original | Linhas | Compl. | Método principal depois | Linhas | Compl. |
|:---------------|---:|---:|:-------------------|---:|---:|
| `Disparo.executar` | 69 | 12 | `Disparo.executar` | 15 | 2 |
| `Relatorio.pdf` | 68 | 9 | `RelatorioPdf.gerar` | 24 | 3 |
| `ContatoService.importar` | 62 | 13 | `ImportacaoContatos.importar` | 14 | 4 |
| `Metricas.sincronizarBrevo` | 54 | 16 | `sincronizar` (`SincronizacaoEventos`) | 19 | 4 |
| `Metricas.aplicarFalhas` | 51 | 26 | `aplicarFalhas` (`SincronizacaoEventos`) | 29 | 11 |
| `Planilha.interpretar` | 45 | 17 | `Planilha.interpretar` | 10 | 3 |

: Os métodos mais problemáticos

Na manutenção, o ganho é achar e mudar uma regra sem ler o resto. Quem for alterar o texto do WhatsApp abre `MontadorWhatsapp`, com 61 linhas, e não um arquivo de 325 que também controla o agendador.

Na reutilização, há casos concretos no código. `LinksPublicos` e `ConteudoCampanha` são usados pelo disparo, pelos envios de teste, pela versão web da newsletter e pela tela de campanha. `DadosRelatorio` atende aos dois formatos, e `SincronizacaoEventos` aceita outro provedor que informe eventos.

Houve custo. O código cresceu 336 linhas, ou 23%, principalmente por causa das declarações das novas classes e assinaturas de métodos, e há mais arquivos para percorrer ao seguir um fluxo do começo ao fim. O acoplamento de algumas telas também subiu: `RelatoriosVM` citava 7 classes do projeto e agora cita 12, porque o que vinha de `Metricas` e `Relatorio` está dividido. Aceitamos a troca porque as novas classes são pequenas e têm um assunto só.

# O que não mudamos

**DAOs estáticos.** Os serviços chamam `CampanhaDAO.buscar(...)` diretamente, o que contraria a inversão de dependências. Trocar por interfaces atingiria todos os serviços do sistema, muito além das cinco funcionalidades. Como os testes já rodam com um banco em memória, o ganho imediato seria pequeno.

**Config.** A classe guarda em atributos estáticos os canais usados nos testes, uma forma de variável global. Ela continua assim pelo mesmo motivo.

**RelatoriosVM.carregar.** Tem 48 linhas e complexidade 15, acima dos nossos limites. É código de tela, e deixamos o foco na camada de serviço. Seria o próximo candidato.

# Conclusão

As cinco funcionalidades fazem o mesmo que antes, com a correção do arquivo de um byte. O que mudou foi o tamanho das partes: nenhum método das classes refatoradas passa de 30 linhas, e o mais complexo caiu de 26 para 11.

Os padrões entraram onde já havia variação no código, como dois canais, dois formatos de relatório e dois tipos de arquivo. Onde só existia um caso, preferimos a chamada direta. Os testes que já existiam, junto com a comparação das saídas, foram o que permitiu mexer em `Disparo` e `Metricas`, as maiores classes do grupo, e conferir o resultado.

# Código-fonte {.unnumbered}

Repositório: <https://github.com/mendes478/Projeto_Hum_Refatorado>. O histórico tem um commit com a versão original e outro com a refatorada, o que permite comparar as duas.

As classes ficam em `src/main/java/com/empresa/humcomunicacao`, nos pacotes `service` e `integracao`. Os testes novos estão em `TrabalhoCsRefatoracaoTest`. Para rodar a suíte e repetir as medições:

```bash
mvn verify
java docs/trabalho-refatoracao/MedirCodigo.java src/main/java
```
