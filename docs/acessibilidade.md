# Acessibilidade

O ADV Editor é uma ferramenta de autoria. Seu público principal é a pessoa responsável por assistir ao vídeo, escrever o roteiro, revisar os tempos e gerar o arquivo ADV. A acessibilidade da interface precisa apoiar tanto a leitura dos campos quanto a compreensão do estado da edição.

## Ordem do fluxo

A ordem esperada de navegação é:

1. ação para escolher um vídeo;
2. título e estado do projeto;
3. superfície de reprodução e posição atual;
4. campo de texto da nova descrição;
5. campo de tempo;
6. ação `Adicionar`;
7. lista de descrições existentes;
8. ações de alterar ou excluir;
9. ação `Salvar projeto`.

O foco não deve saltar para uma entrada antiga sem que ela tenha sido selecionada. Depois de adicionar ou excluir, o usuário precisa receber um retorno claro sobre a quantidade de descrições e o estado de salvamento.

## Campos e ações

- O campo de texto deve informar que recebe a descrição da cena.
- O campo de tempo deve informar o formato `HH:mm:ss,SSS`.
- `Adicionar` deve indicar quando está desabilitado por falta de texto ou tempo válido.
- Cada item da lista deve anunciar número, tempo e conteúdo de forma que o autor consiga identificar a entrada antes de alterá-la ou excluí-la.
- `Salvar projeto` deve indicar quando existem alterações pendentes e quando o salvamento terminou.

## Tamanho e contraste

- Os controles devem ter área de toque ampla.
- O texto deve respeitar as configurações de fonte do Android.
- O contraste entre texto, borda e fundo precisa continuar suficiente em estados normal, focado, pressionado, desabilitado e de erro.
- O estado de erro deve ser expresso por mensagem, não apenas por mudança de cor.
- Textos longos devem quebrar linha sem ficar escondidos atrás de ações.

## Estados importantes

A interface precisa diferenciar:

- nenhum vídeo selecionado;
- vídeo sendo importado;
- vídeo pronto para edição;
- projeto existente reaberto;
- nenhuma descrição criada;
- descrição em preenchimento;
- alterações ainda não salvas;
- tempo, texto ou parâmetro inválido;
- salvamento em andamento;
- projeto salvo;
- falha de leitura ou escrita.

Esses estados são especialmente importantes para leitores de tela, pois uma alteração visual pequena pode não ser percebida pelo autor.

## TalkBack

Com o TalkBack ativo, testar a escolha do vídeo, a leitura do tempo atual, o preenchimento do texto, a ação de adicionar, a leitura da lista, a exclusão e o salvamento. A reprodução do vídeo não deve ocultar o foco do campo que está sendo editado.

O Editor não deve anunciar mensagens repetidas a cada mudança da posição do vídeo. O tempo sugerido precisa ser atualizado sem retirar o foco do campo de texto ou do controle que o autor está utilizando.

## Fontes aumentadas e idiomas

Testar pelo menos uma configuração de fonte ampliada. O campo de texto e a lista precisam crescer verticalmente, sem cortar o conteúdo. As traduções e os textos em português, inglês e espanhol devem ser revisados para evitar botões com conteúdo truncado.

## Roteiro de verificação

- selecionar um vídeo com TalkBack;
- localizar o campo de texto sem depender da posição visual;
- preencher uma descrição e adicionar;
- ouvir o anúncio de que a lista foi atualizada;
- selecionar uma entrada e alterar seu texto;
- excluir uma entrada e confirmar a ação;
- salvar e identificar o resultado;
- aumentar a fonte e repetir o fluxo;
- girar a tela sem perder os dados ainda não salvos.
