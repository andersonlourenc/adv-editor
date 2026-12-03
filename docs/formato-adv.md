# Formato ADV

## Finalidade

O ADV Editor cria um roteiro textual que será lido pelo ADV Player. Cada entrada relaciona uma descrição a uma posição ou intervalo do vídeo e registra os parâmetros usados pelo mecanismo de síntese de voz.

O Editor não incorpora a audiodescrição ao vídeo, não recodifica a mídia e não gera uma gravação de voz. Seu resultado é um arquivo `.adv` separado.

## Organização dos arquivos

Ao salvar um projeto, o Editor mantém o vídeo e o roteiro na pasta `Movies/videos`. O nome do roteiro é derivado do nome do vídeo:

```text
filme.mp4
filme.adv
```

Essa convenção permite que o Player encontre o par sem que o usuário precise selecionar o ADV separadamente.

## Estrutura de uma entrada

O Editor grava cada entrada com número, intervalo, parâmetros e texto:

```text
1
00:00:05,000 --> 00:00:07,500
70:200:50
Uma pessoa atravessa a rua.
```

Entre os blocos é gravada uma linha em branco. O Editor ordena as descrições pela posição inicial antes de gerar o arquivo e renumera os blocos de forma sequencial.

## Campos e validações

- **Número:** criado automaticamente pelo Editor.
- **Tempo inicial:** posição em milissegundos, informada pelo campo de tempo ou capturada da posição corrente do vídeo.
- **Tempo final:** pode ser igual ao início ou posterior; não pode ser anterior.
- **Velocidade:** inteiro maior que zero.
- **Volume:** inteiro entre `0` e `200`.
- **Tom:** inteiro entre `0` e `99`.
- **Texto:** obrigatório e não pode ser composto apenas por espaços.

O Editor rejeita entradas inválidas antes do salvamento. Também alerta quando as marcações ficam próximas demais para uma revisão adequada do roteiro.

## Tempo

O campo aceita o padrão `HH:mm:ss,SSS`, com vírgula ou ponto antes dos milissegundos. O arquivo produzido utiliza o intervalo completo:

```text
00:00:05,000 --> 00:00:07,500
```

Usar um intervalo final maior que o inicial ajuda a documentar a janela pretendida para a fala, embora o Player utilize principalmente a posição inicial para decidir quando iniciar a descrição.

## Parâmetros de voz

O formato completo é:

```text
velocidade:volume:tom
```

Exemplo:

```text
70:200:50
```

O Editor também interpreta arquivos externos com dois parâmetros:

```text
70:100
```

Quando o tom não está presente, o valor de domínio utilizado é `50`. Ao salvar novamente, o Editor escreve o formato completo com os três parâmetros.

## Codificação e normalização

Os novos arquivos são gravados em UTF-8, preservando caracteres acentuados e Unicode. O texto digitado é aparado nas extremidades e as quebras de linha internas são convertidas em espaços no arquivo final, para que cada descrição seja gravada como um bloco textual único.

O Editor não converte automaticamente arquivos ISO-8859-1 para UTF-8 durante a leitura. Para editar um arquivo produzido com outra codificação, ele deve estar em UTF-8 ou ser convertido antes da importação. O Player possui uma estratégia de leitura mais ampla e tenta ISO-8859-1 quando UTF-8 não é válido.

## Exemplo de saída

```text
1
00:00:04,000 --> 00:00:06,500
80:100:50
Uma pessoa caminha por uma paisagem seca.

2
00:00:09,000 --> 00:00:12,000
70:200:50
Uma cerca atravessa o caminho.
```
