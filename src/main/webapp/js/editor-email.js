window.humEditorEmail = (function () {
    const CINCO_MINUTOS = 5 * 60 * 1000;

    let moldura = null;
    let dados = null;
    let lembrete = null;

    function manterSessao() {
        zAu.send(new zk.Event(zk.Desktop.$(), 'dummy', null, {ignorable: true}));
    }

    function avisarAoSair(evento) {
        evento.preventDefault();
        evento.returnValue = '';
    }

    return {
        abrir(novosDados) {
            if (moldura) {
                return;
            }
            dados = novosDados;
            moldura = document.createElement('div');
            moldura.className = 'editor-email';
            const iframe = document.createElement('iframe');
            iframe.title = 'Editor de e-mail';
            iframe.src = '/editor/email.html';
            moldura.appendChild(iframe);
            document.body.appendChild(moldura);
            lembrete = setInterval(manterSessao, CINCO_MINUTOS);
            window.addEventListener('beforeunload', avisarAoSair);
        },

        dados() {
            return dados;
        },

        concluir(html, projeto) {
            zkbind.$('$telaCampanha').command('salvarLayoutEmail', {html: html, projeto: projeto});
        },

        erro(mensagem) {
            if (moldura) {
                moldura.querySelector('iframe').contentWindow.humEditor.mostrarErro(mensagem);
            }
        },

        fechar() {
            if (moldura) {
                moldura.remove();
                moldura = null;
                dados = null;
                clearInterval(lembrete);
                window.removeEventListener('beforeunload', avisarAoSair);
            }
        }
    };
})();
