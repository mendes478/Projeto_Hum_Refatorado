(function () {
    'use strict';

    const ponte = window.parent !== window ? window.parent.humEditorEmail : null;
    const dados = ponte ? ponte.dados() : null;
    const traducao = window.exports.default;

    if (!dados) {
        document.getElementById('editor').textContent = 'Abra o editor pela tela de campanha.';
        return;
    }

    const VERDE = '#33a26b';
    const NOME_FONTE = 'Arial, Helvetica, sans-serif';
    const FONTE = 'font-family:' + NOME_FONTE + ';';
    const ESTILO_TEXTO = FONTE + 'font-size:15px;line-height:1.5;color:#1d1b20;';
    const ESTILO_TITULO = FONTE + 'font-weight:bold;line-height:1.25;color:#1d1b20;';
    const ESTILO_TABELA = 'width:100%;border-collapse:collapse;';
    const ATRIBUTOS_TABELA = 'role="presentation" cellpadding="0" cellspacing="0" border="0"';
    const LIMITE_ENVIO = 1900000; // o Tomcat recusa formulários acima de 2 MB
    const TAMANHO_MAXIMO_IMAGEM = 5 * 1024 * 1024;

    function escapar(texto) {
        const el = document.createElement('div');
        el.textContent = texto;
        return el.innerHTML.replace(/"/g, '&quot;');
    }

    function paragrafo(html) {
        return '<p style="margin:0;padding:0 24px 12px 24px;' + ESTILO_TEXTO + '">' + html + '</p>';
    }

    function paragrafos(texto) {
        return (texto || '').trim().split(/\r?\n\s*\r?\n/)
            .filter((p) => p.trim())
            .map((p) => paragrafo(escapar(p.trim()).replace(/\r?\n/g, '<br/>')))
            .join('');
    }

    function botao(texto, link) {
        return '<div style="padding:16px 24px;text-align:center;">'
            + '<a href="' + escapar(link) + '" style="display:inline-block;padding:12px 24px;border-radius:8px;background-color:' + VERDE + ';'
            + 'color:#ffffff;' + FONTE + 'font-size:15px;font-weight:bold;text-decoration:none;">' + escapar(texto) + '</a></div>';
    }

    function cabecalho() {
        return '<table ' + ATRIBUTOS_TABELA + ' width="100%" style="' + ESTILO_TABELA + 'border-bottom:3px solid ' + VERDE + ';"><tr>'
            + '<td align="center" style="padding:16px;"><img src="/img/logo-hum.png" width="96" height="96" '
            + 'alt="HUM - Hospital Universitário Regional de Maringá" style="display:block;width:96px;height:96px;"/></td></tr></table>';
    }

    function esqueleto(conteudo) {
        const coluna = 'data-hum-coluna="" width="100%" style="width:100%;max-width:600px;border-collapse:collapse;';
        return '<table ' + ATRIBUTOS_TABELA + ' width="100%" style="' + ESTILO_TABELA + '"><tr>'
            + '<td align="center" style="padding:24px 12px;background-color:#f4f7f6;">'
            + '<table ' + ATRIBUTOS_TABELA + ' ' + coluna + 'background-color:#ffffff;"><tr>'
            + '<td data-hum-conteudo="" style="height:120px;padding:0;vertical-align:top;' + ESTILO_TEXTO + '">' + conteudo + '</td></tr></table>'
            + '<table ' + ATRIBUTOS_TABELA + ' ' + coluna + '"><tr>'
            + '<td data-hum-rodape="" align="center" style="padding:16px 24px;' + FONTE + 'font-size:11px;line-height:1.5;color:#6c757d;">'
            + dados.rodape + '</td></tr></table>'
            + '</td></tr></table>';
    }

    function modeloInicial() {
        const titulo = '<h1 style="margin:0;padding:24px 24px 12px 24px;font-size:24px;' + ESTILO_TITULO + '">'
            + escapar(dados.assunto || 'Título da notícia') + '</h1>';
        const texto = paragrafos(dados.texto) || paragrafo('Escreva aqui o texto da notícia.');
        return esqueleto(cabecalho() + titulo + texto + (dados.link ? botao('Ler a notícia completa', dados.link) : ''));
    }

    function secao(larguras) {
        const classe = larguras.length > 1 ? ' class="hum-coluna"' : '';
        const celulas = larguras.map((l) => '<td' + classe + ' width="' + l + '%" style="width:' + l + '%;padding:0;vertical-align:top;"></td>').join('');
        return '<table ' + ATRIBUTOS_TABELA + ' width="100%" style="' + ESTILO_TABELA + 'height:60px;"><tr>' + celulas + '</tr></table>';
    }

    function cartao(colunas) {
        const item = '<td class="hum-coluna" width="' + (100 / colunas) + '%" style="width:' + (100 / colunas) + '%;padding:12px;vertical-align:top;">'
            + '<img alt="" style="display:block;width:100%;max-width:100%;"/>'
            + '<h3 style="margin:12px 0 6px 0;font-size:17px;' + ESTILO_TITULO + '">Título</h3>'
            + '<p style="margin:0;' + ESTILO_TEXTO + '">Um resumo curto sobre este assunto.</p></td>';
        return '<table ' + ATRIBUTOS_TABELA + ' width="100%" style="' + ESTILO_TABELA + '"><tr>' + item.repeat(colunas) + '</tr></table>';
    }

    function linhaDaLista() {
        return '<table ' + ATRIBUTOS_TABELA + ' width="100%" style="' + ESTILO_TABELA + '"><tr>'
            + '<td class="hum-coluna" width="35%" style="width:35%;padding:12px;vertical-align:top;"><img alt="" style="display:block;width:100%;max-width:100%;"/></td>'
            + '<td class="hum-coluna" width="65%" style="width:65%;padding:12px;vertical-align:top;">'
            + '<h3 style="margin:0 0 6px 0;font-size:17px;' + ESTILO_TITULO + '">Título</h3>'
            + '<p style="margin:0;' + ESTILO_TEXTO + '">Um resumo curto sobre este assunto.</p></td></tr></table>';
    }

    const ESTRUTURA = 'Estrutura';
    const CONTEUDO = 'Conteúdo';
    const BLOCOS = {
        'sect100': {label: '1 coluna', category: ESTRUTURA, content: secao([100])},
        'sect50': {label: '2 colunas', category: ESTRUTURA, content: secao([50, 50])},
        'sect30': {label: '3 colunas', category: ESTRUTURA, content: secao([33.33, 33.33, 33.34])},
        'sect37': {label: '2 colunas (30/70)', category: ESTRUTURA, content: secao([30, 70])},
        'text-sect': {
            label: 'Título e texto', category: CONTEUDO,
            content: '<h2 style="margin:0;padding:16px 24px 8px 24px;font-size:20px;' + ESTILO_TITULO + '">Título</h2>' + paragrafo('Escreva aqui o seu texto.')
        },
        'text': {
            label: 'Texto', category: CONTEUDO,
            content: {type: 'text', content: 'Escreva aqui o seu texto.', style: {padding: '8px 24px', 'font-family': NOME_FONTE, 'font-size': '15px', 'line-height': '1.5', color: '#1d1b20'}}
        },
        'image': {label: 'Imagem', category: CONTEUDO, content: {type: 'image', style: {display: 'block', 'max-width': '100%'}}},
        'button': {
            label: 'Botão', category: CONTEUDO,
            content: botao('Ler a notícia completa', '').replace(' href=""', '')
        },
        'link': {label: 'Link', category: CONTEUDO, content: {type: 'link', content: 'Texto do link', style: {color: '#3b967c', 'font-family': NOME_FONTE}}},
        'divider': {
            label: 'Divisor', category: CONTEUDO,
            content: '<table ' + ATRIBUTOS_TABELA + ' width="100%" style="' + ESTILO_TABELA + '"><tr><td style="padding:12px 24px;">'
                + '<table ' + ATRIBUTOS_TABELA + ' width="100%" style="' + ESTILO_TABELA + '"><tr><td style="height:1px;font-size:1px;line-height:1px;background-color:#d8efe8;">&nbsp;</td></tr></table>'
                + '</td></tr></table>'
        },
        'quote': {
            label: 'Destaque', category: CONTEUDO,
            content: '<blockquote style="margin:12px 24px;padding:12px 16px;border-left:4px solid ' + VERDE + ';background-color:#f9fff6;' + ESTILO_TEXTO + 'font-style:italic;">Uma frase para destacar.</blockquote>'
        },
        'grid-items': {label: 'Cartões lado a lado', category: CONTEUDO, content: cartao(2)},
        'list-items': {label: 'Lista com imagem', category: CONTEUDO, content: linhaDaLista() + linhaDaLista()}
    };

    function enviarImagem(arquivo) {
        if (arquivo.size > TAMANHO_MAXIMO_IMAGEM) {
            mostrarErro(arquivo.name + ': a imagem passa de 5 MB. Reduza o tamanho dela: imagens grandes demoram a abrir no e-mail.');
            return Promise.resolve();
        }
        const corpo = new FormData();
        corpo.append('arquivo', arquivo);
        return fetch('/imagens-email/', {method: 'POST', credentials: 'same-origin', headers: {'X-Requested-With': 'hum-editor'}, body: corpo})
            .then((resposta) => resposta.json().catch(() => ({})).then((json) => {
                if (!resposta.ok) {
                    throw new Error(json.erro || 'não foi possível enviar a imagem.');
                }
                editor.AssetManager.add(json.data, {at: 0});
            }))
            .catch((erro) => mostrarErro(arquivo.name + ': ' + erro.message));
    }

    function enviarImagens(evento) {
        ocultarErro();
        Array.from((evento.dataTransfer || evento.target).files)
            .reduce((fila, arquivo) => fila.then(() => enviarImagem(arquivo)), Promise.resolve());
    }

    function carregarGaleria() {
        editor.AssetManager.add({type: 'image', src: '/img/logo-hum.png', name: 'Logo do HUM'});
        fetch('/imagens-email/', {credentials: 'same-origin'})
            .then((resposta) => (resposta.ok ? resposta.json() : {data: []}))
            .then((json) => editor.AssetManager.add(json.data))
            .catch(() => null);
    }

    function mesclar(base, extra) {
        Object.keys(extra).forEach((chave) => {
            const valor = extra[chave];
            base[chave] = valor && typeof valor === 'object' ? mesclar(base[chave] || {}, valor) : valor;
        });
        return base;
    }

    const mensagens = mesclar(traducao, {
        assetManager: {inputPlh: 'https://endereco/da/imagem.jpg', uploadTitle: 'Solte as imagens aqui ou clique para enviar (PNG, JPG ou GIF, até 5 MB)'},
        domComponents: {names: {'': 'Bloco', wrapper: 'E-mail', cell: 'Coluna', row: 'Linha', table: 'Seção', body: 'E-mail'}},
        panels: {
            buttons: {
                titles: {
                    'sw-visibility': 'Mostrar ou ocultar as linhas guia',
                    preview: 'Ver como vai ficar',
                    'open-sm': 'Aparência do bloco selecionado',
                    'open-tm': 'Link e descrição do bloco selecionado',
                    'open-blocks': 'Blocos para arrastar',
                    'set-device-desktop': 'Ver no computador',
                    'set-device-mobile': 'Ver no celular',
                    undo: 'Desfazer',
                    redo: 'Refazer',
                    'canvas-clear': 'Limpar o e-mail'
                }
            }
        },
        styleManager: {
            empty: 'Selecione um bloco para mudar a aparência dele',
            sectors: {texto: 'Texto', fundo: 'Fundo e borda', espacos: 'Tamanho e espaços'},
            properties: {
                'font-family': 'Fonte',
                'font-size': 'Tamanho',
                'font-weight': 'Espessura',
                color: 'Cor do texto',
                'line-height': 'Altura da linha',
                'text-align': 'Alinhamento',
                'background-color': 'Cor de fundo',
                'border-radius': 'Cantos arredondados',
                padding: 'Espaço interno',
                margin: 'Espaço externo'
            }
        },
        traitManager: {
            empty: 'Selecione um botão, link ou imagem',
            label: 'Configurações',
            traits: {
                labels: {href: 'Endereço do link', alt: 'Descrição da imagem'},
                attributes: {href: {placeholder: 'https://...'}, alt: {placeholder: 'O que a imagem mostra'}}
            }
        }
    });

    function icone(caminho) {
        return '<svg viewBox="0 0 24 24"><path fill="currentColor" d="' + caminho + '"/></svg>';
    }

    const SETORES = [
        {
            id: 'texto', name: 'Texto', open: true,
            properties: [
                {
                    extend: 'font-family',
                    default: NOME_FONTE,
                    options: [
                        {id: NOME_FONTE, label: 'Arial'},
                        {id: 'Verdana, Geneva, sans-serif', label: 'Verdana'},
                        {id: 'Tahoma, Geneva, sans-serif', label: 'Tahoma'},
                        {id: 'Trebuchet MS, Helvetica, sans-serif', label: 'Trebuchet'},
                        {id: 'Georgia, serif', label: 'Georgia'},
                        {id: 'Times New Roman, Times, serif', label: 'Times New Roman'}
                    ]
                },
                'font-size',
                {extend: 'font-weight', options: [{id: 'normal', label: 'Normal'}, {id: 'bold', label: 'Negrito'}]},
                'color',
                {
                    extend: 'text-align',
                    options: [
                        {id: 'left', title: 'Esquerda', label: icone('M3 3h18v2H3V3m0 4h12v2H3V7m0 4h18v2H3v-2m0 4h12v2H3v-2m0 4h18v2H3v-2Z')},
                        {id: 'center', title: 'Centro', label: icone('M3 3h18v2H3V3m3 4h12v2H6V7m-3 4h18v2H3v-2m3 4h12v2H6v-2m-3 4h18v2H3v-2Z')},
                        {id: 'right', title: 'Direita', label: icone('M3 3h18v2H3V3m6 4h12v2H9V7m-6 4h18v2H3v-2m6 4h12v2H9v-2m-6 4h18v2H3v-2Z')},
                        {id: 'justify', title: 'Justificado', label: icone('M3 3h18v2H3V3m0 4h18v2H3V7m0 4h18v2H3v-2m0 4h18v2H3v-2m0 4h18v2H3v-2Z')}
                    ]
                },
                'line-height'
            ]
        },
        {id: 'fundo', name: 'Fundo e borda', open: false, properties: ['background-color', 'border-radius', 'border']},
        {id: 'espacos', name: 'Tamanho e espaços', open: false, properties: ['width', 'height', 'padding', 'margin']}
    ];

    const editor = grapesjs.init({
        container: '#editor',
        height: '100%',
        fromElement: false,
        storageManager: false,
        noticeOnUnload: false,
        protectedCss: '',
        canvasCss: 'body{margin:0;}',
        i18n: {locale: 'pt', detectLocale: false, localeFallback: 'pt', messages: {pt: mensagens}},
        selectorManager: {componentFirst: true},
        undoManager: {trackSelection: false},
        styleManager: {sectors: SETORES},
        richTextEditor: {actions: ['bold', 'italic', 'underline', 'strikethrough', 'link']},
        assetManager: {
            upload: '/imagens-email/',
            uploadFile: enviarImagens,
            embedAsBase64: false,
            autoAdd: false
        },
        plugins: ['grapesjs-preset-newsletter'],
        pluginsOpts: {
            'grapesjs-preset-newsletter': {
                blocks: Object.keys(BLOCOS),
                block: (id) => BLOCOS[id],
                useCustomTheme: false,
                updateStyleManager: false,
                showStylesOnChange: false
            }
        }
    });

    function ajustarPaineis() {
        const paineis = editor.Panels;
        ['fullscreen', 'export-template', 'gjs-open-import-template', 'gjs-toggle-images'].forEach((id) => paineis.removeButton('options', id));
        paineis.removeButton('devices-c', 'set-device-tablet');
        paineis.removeButton('views', 'open-layers');
        // O plugin usa um nome antigo deste comando, que a pré-visualização não reconhece: as linhas guia ficariam visíveis nela.
        paineis.getButton('options', 'sw-visibility').set('command', 'core:component-outline');
        const titulos = mensagens.panels.buttons.titles;
        ['options', 'devices-c', 'views'].forEach((painel) => {
            paineis.getPanel(painel).get('buttons').forEach((botaoPainel) => {
                const titulo = titulos[botaoPainel.id];
                if (titulo) {
                    botaoPainel.set('attributes', {title: titulo});
                }
                if (painel !== 'options') {
                    botaoPainel.set('togglable', false);
                }
            });
        });
        editor.on('component:selected', (componente) => {
            const aba = componente && componente.is('link') ? 'open-tm' : 'open-sm';
            paineis.getButton('views', aba).set('active', true);
        });
        editor.on('block:drag:stop', (componente, bloco) => {
            if (componente && bloco.getId() === 'button') {
                editor.select(componente.components().at(0));
            }
        });
    }

    function ajustarTipos() {
        editor.Components.addType('link', {model: {defaults: {traits: ['href']}}});
        editor.Components.addType('image', {model: {defaults: {traits: ['alt']}}});
        const titulos = {bold: 'Negrito', italic: 'Itálico', underline: 'Sublinhado', strikethrough: 'Riscado', link: 'Link'};
        Object.keys(titulos).forEach((id) => {
            const acao = editor.RichTextEditor.get(id);
            if (acao) {
                acao.attributes = {title: titulos[id]};
            }
        });
    }

    function ajustarComandos() {
        editor.Commands.add('canvas-clear', (ed) => {
            if (window.confirm('Limpar todo o conteúdo do e-mail?')) {
                ed.Css.clear();
                ed.setComponents(esqueleto(''));
                prepararLayout();
            }
        });
    }

    function buscar(componente, atributo) {
        if (componente.getAttributes()[atributo] !== undefined) {
            return componente;
        }
        return componente.components().models.map((filho) => buscar(filho, atributo)).find(Boolean) || null;
    }

    function prepararLayout() {
        editor.Css.setRule('.hum-coluna', {display: 'block !important', width: '100% !important', 'box-sizing': 'border-box'},
            {atRuleType: 'media', atRuleParams: '(max-width: 620px)'});

        const corpo = editor.getWrapper();
        const area = buscar(corpo, 'data-hum-conteudo');
        const rodape = buscar(corpo, 'data-hum-rodape');
        corpo.set({selectable: false, hoverable: false, droppable: false, highlightable: false});

        const fixar = (componente) => {
            if (componente === area) {
                componente.set({draggable: false, removable: false, copyable: false});
                return;
            }
            componente.set({draggable: false, droppable: false, removable: false, copyable: false});
            componente.components().forEach(fixar);
        };
        corpo.components().forEach(fixar);

        const congelar = (componente) => {
            componente.set({selectable: false, hoverable: false, highlightable: false, editable: false, badgable: false});
            componente.components().forEach(congelar);
        };
        if (rodape) {
            congelar(rodape);
        }
    }

    const aviso = document.getElementById('aviso');
    let esconderAviso = null;

    function mostrarErro(mensagem) {
        clearTimeout(esconderAviso);
        aviso.textContent = mensagem;
        aviso.hidden = false;
        esconderAviso = setTimeout(ocultarErro, 12000);
        liberarConcluir();
    }

    function ocultarErro() {
        aviso.hidden = true;
    }

    function gerarDocumento() {
        const doc = new DOMParser().parseFromString(editor.runCommand('gjs-get-inlined-html'), 'text/html');
        const rodape = doc.querySelector('[data-hum-rodape]');
        if (rodape) {
            rodape.removeAttribute('data-hum-rodape');
            rodape.textContent = '';
            rodape.appendChild(doc.createComment('HUM_RODAPE'));
        }
        const area = doc.querySelector('[data-hum-conteudo]');
        if (area) {
            area.removeAttribute('data-hum-conteudo');
        }
        // O Outlook no Windows ignora max-width: só ele enxerga esta tabela de 600 px em volta da coluna.
        doc.querySelectorAll('[data-hum-coluna]').forEach((tabela) => {
            tabela.removeAttribute('data-hum-coluna');
            tabela.before(doc.createComment('[if mso]><table role="presentation" width="600" align="center" cellpadding="0" cellspacing="0" border="0"><tr><td><![endif]'));
            tabela.after(doc.createComment('[if mso]></td></tr></table><![endif]'));
        });
        return doc;
    }

    function acharProblema(doc) {
        const corpo = doc.body;
        if (!corpo.textContent.trim() && !corpo.querySelector('img')) {
            return 'O e-mail está vazio. Arraste blocos para a área branca.';
        }
        const imagemSemArquivo = Array.from(corpo.querySelectorAll('img')).some((img) => {
            const src = img.getAttribute('src') || '';
            return !src || src.startsWith('data:');
        });
        if (imagemSemArquivo) {
            return 'Há uma imagem sem arquivo. Clique duas vezes nela e escolha ou envie uma imagem.';
        }
        const semEndereco = Array.from(corpo.querySelectorAll('a')).find((a) => !/^(https?:|mailto:|tel:)/i.test(a.getAttribute('href') || ''));
        if (semEndereco) {
            return 'O link "' + semEndereco.textContent.trim() + '" está sem endereço. Clique nele e preencha o campo "Endereço do link".';
        }
        return null;
    }

    const botaoConcluir = document.getElementById('concluir');
    let semResposta = null;

    function liberarConcluir() {
        clearTimeout(semResposta);
        botaoConcluir.disabled = false;
    }

    function concluir() {
        ocultarErro();
        confirmarEdicaoDeTexto();
        const doc = gerarDocumento();
        const problema = acharProblema(doc);
        if (problema) {
            mostrarErro(problema);
            return;
        }
        const html = doc.head.innerHTML + doc.body.innerHTML;
        const projeto = JSON.stringify(Object.assign(editor.getProjectData(), {assets: []}));
        if (encodeURIComponent(JSON.stringify({html: html, projeto: projeto})).length > LIMITE_ENVIO) {
            mostrarErro('O layout ficou grande demais para salvar. Remova alguns blocos ou divida o conteúdo.');
            return;
        }
        botaoConcluir.disabled = true;
        semResposta = setTimeout(() => mostrarErro('O servidor não respondeu. Verifique a conexão e tente de novo.'), 20000);
        ponte.concluir(html, projeto);
    }

    // O GrapesJS só grava o texto que está sendo digitado quando a seleção sai dele.
    function confirmarEdicaoDeTexto() {
        editor.select([]);
    }

    // Sem o armazenamento do GrapesJS o getDirtyCount fica sempre em zero: quem sabe das alterações é o histórico.
    function cancelar() {
        confirmarEdicaoDeTexto();
        if (!editor.UndoManager.hasUndo() || window.confirm('Descartar as alterações feitas no layout?')) {
            ponte.fechar();
        }
    }

    window.humEditor = {mostrarErro: mostrarErro};
    botaoConcluir.addEventListener('click', concluir);
    document.getElementById('cancelar').addEventListener('click', cancelar);

    ajustarTipos();
    ajustarPaineis();
    ajustarComandos();

    editor.onReady(() => {
        if (dados.projeto) {
            editor.loadProjectData(JSON.parse(dados.projeto));
        } else {
            editor.setComponents(modeloInicial());
        }
        prepararLayout();
        carregarGaleria();
        editor.Panels.getButton('options', 'sw-visibility').set('active', true);
        editor.UndoManager.clear();
    });
})();
