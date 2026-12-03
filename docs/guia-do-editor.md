# Guia de uso do ADV Editor

## Objetivo

O ADV Editor é uma ferramenta de autoria de audiodescrição. Ele permite acompanhar um vídeo, registrar o texto que deve ser narrado em momentos específicos, revisar as entradas e gerar um arquivo `.adv` para uso no ADV Player.

O Editor não edita imagens do vídeo, não corta a mídia, não mistura uma faixa de áudio e não produz automaticamente o texto da audiodescrição. O trabalho de descrição continua sendo realizado pelo autor.

## Preparação

Antes de iniciar, confirme que:

- existe um vídeo no armazenamento do aparelho;
- o aparelho possui espaço para copiar o vídeo para `Movies/videos`;
- o Android possui uma voz de síntese configurada, caso a revisão também seja feita no Player;
- o vídeo tem duração suficiente para os intervalos que serão registrados.

## Criar um novo projeto

1. Abra o ADV Editor.
2. Toque no botão `+`.
3. Escolha um vídeo pelo seletor do Android.
4. Aguarde a importação, quando o arquivo ainda não estiver em `Movies/videos`.
5. Confira o título e a imagem do vídeo.

O Editor utiliza `Movies/videos` como pasta de trabalho. Quando o vídeo escolhido está em outra pasta, uma cópia é preparada nessa localização. O vídeo original não é alterado.

## Adicionar uma descrição

1. Reproduza o vídeo até o momento em que a descrição deve começar.
2. Confira o tempo sugerido pelo Editor.
3. Escreva uma descrição objetiva da informação visual relevante.
4. Ajuste o tempo manualmente se necessário.
5. Toque em `Adicionar`.
6. Confira a entrada na lista.

O tempo sugerido é um ponto de partida. O autor deve ouvir e revisar o resultado, porque a duração da fala depende do tamanho do texto, da velocidade escolhida e da voz do dispositivo.

## Editar uma descrição

Selecione uma entrada já criada para carregar seus dados no formulário. Revise o texto, o tempo ou os parâmetros de voz e confirme a alteração. A lista continua organizada pela posição da descrição no vídeo.

## Excluir uma descrição

Use a ação `Excluir` da entrada correspondente. Antes de remover, confirme o tempo e o texto, porque a exclusão altera a lista que será salva no arquivo ADV.

## Salvar o projeto

1. Revise a lista do início ao fim.
2. Verifique se não há texto vazio ou marcações muito próximas.
3. Toque em `Salvar projeto`.
4. Aguarde a confirmação.

O Editor salva o ADV com o nome derivado do vídeo:

```text
Movies/videos/
  curta.mp4
  curta.adv
```

Se já existir um roteiro, o arquivo é substituído por uma gravação temporária validada. O repositório mantém uma cópia de segurança durante o processo para reduzir o risco de perda em caso de interrupção.

## Reabrir um projeto

Quando um vídeo que já possui ADV é selecionado, o Editor tenta carregar as descrições existentes. Assim, o autor pode continuar a revisão, alterar uma entrada ou excluir partes do roteiro sem começar novamente.

## Erros comuns

| Situação | Causa provável | Ação |
| --- | --- | --- |
| `Adicionar` desabilitado | texto vazio ou tempo inválido | preencher o texto e usar o formato indicado |
| vídeo não aparece | extensão não aceita ou acesso indisponível | conferir a mídia e selecionar novamente |
| cópia não termina | armazenamento insuficiente ou fonte indisponível | liberar espaço e repetir a importação |
| projeto não salva | pasta sem acesso ou entrada inválida | autorizar `Movies/videos` e revisar os erros |
| descrição não aparece no Player | nomes-base diferentes | usar o mesmo nome antes das extensões |
| fala começa cortada | marcações muito próximas ou texto longo | revisar o intervalo e reduzir o texto |

## Revisão antes de entregar

- [ ] O vídeo está em `Movies/videos`.
- [ ] O arquivo `.adv` tem o mesmo nome-base.
- [ ] Todas as descrições têm texto.
- [ ] Os tempos estão em ordem.
- [ ] Não existem duas falas sobrepostas sem espaço suficiente.
- [ ] O idioma e a voz foram considerados para o público do conteúdo.
- [ ] O projeto foi salvo e reaberto para conferência.
- [ ] O par foi testado no ADV Player.
