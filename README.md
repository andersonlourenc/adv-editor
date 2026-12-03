# ADV Editor

Aplicativo Android para criação e revisão de roteiros de audiodescrição.

## Sobre o aplicativo

O ADV Editor permite selecionar um vídeo, escrever descrições associadas a momentos específicos e salvar um arquivo ADV para utilização no ADV Player.

O editor não modifica o vídeo e não gera descrições automaticamente.

## Recursos

- Seleção e visualização do vídeo.
- Criação de descrições temporizadas.
- Alteração de descrições existentes.
- Exclusão de descrições.
- Validação de texto e tempo.
- Organização das descrições por posição.
- Salvamento dos arquivos ADV em UTF-8.

## Como usar

1. Selecione um vídeo.
2. Posicione o vídeo no momento desejado.
3. Escreva a descrição da cena.
4. Adicione a marcação.
5. Revise, altere ou exclua descrições quando necessário.
6. Salve o arquivo ADV.

## Local dos arquivos

Os arquivos são salvos na pasta `Movies/videos`.

O vídeo e o arquivo ADV utilizam o mesmo nome-base:

```text
filme.mp4
filme.adv
```

## Formato de saída

Os novos arquivos são gravados em UTF-8 e utilizam os parâmetros de velocidade, volume e tom da voz. A especificação está em [docs/formato-adv.md](docs/formato-adv.md).

## Tecnologias

- Kotlin
- Jetpack Compose
- AndroidX Media3 e ExoPlayer
- Storage Access Framework

## Testes e compilação

Executar os testes unitários:

```powershell
.\gradlew.bat testDebugUnitTest
```

Gerar o APK de depuração:

```powershell
.\gradlew.bat assembleDebug
```

Mais informações estão disponíveis nos guias da pasta `docs/`.

## Documentação

- [Formato ADV](docs/formato-adv.md)
- [Arquitetura e testes](docs/arquitetura-e-testes.md)
- [Acessibilidade](docs/acessibilidade.md)
- [Guia de uso do Editor](docs/guia-do-editor.md)

## Limitações conhecidas

- A descrição é escrita manualmente pelo autor.
- A qualidade da audiodescrição depende do texto e da marcação escolhida.
- A visualização da voz depende do mecanismo de síntese instalado no dispositivo.
