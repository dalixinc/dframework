# Trying Office's recovery with a real loss of power

This turns a virtual machine off with no warning, which can damage files on it. **Do it only on a clone, never on the machine you work in.** It takes about 20 minutes.

## Make the clone

1. Shut down the Zorin virtual machine properly. In VirtualBox, right-click it and choose **Clone…**.
2. Call it `Zorin power test`, and choose **Generate new MAC addresses for all network adapters**. A **Linked clone** is enough: it's quick, and takes little disk space. **It needs the original.** VirtualBox makes a
   snapshot in the original for it, so keep both the original and that snapshot until you've removed the clone. A **Full clone** works too, but takes as much space as the original.
3. Start **the clone**, and check its name in the window's title before you go on.

## Turn off the power

1. In the clone, open a terminal in the DFramework folder, on the branch to test, and run `./gradlew :dframework-office:run`.
2. In DVerba, type a few lines, ending with the time. **Don't save.**
3. In DNumeri, type some numbers and a formula, pressing Enter after each. Don't save that either.
4. Open a text file you don't mind losing, make some words bold, and don't save.
5. Wait 15 seconds without typing.
6. Go back to the first document and type for about 20 seconds: `1 2 3 4` and so on. While you're still typing, or straight after, close the clone's window and choose **Power off the machine**.
   Not *Send the shutdown signal*, and not *Save the machine state*.

## See what comes back

1. Start the clone again, and run Office the same way. It should list three things in **Recover Documents**.
2. Open each. Check that the numbers go nearly as far as you typed, that the formula is still a formula, and that the bold is there.
3. Check that the text file itself hasn't changed.
4. Try it again with `./gradlew :dframework-office-fx:run`, for JavaFX.

Write down the last number you typed and the last that came back. More than about ten seconds lost, a missing document, or a copy listed as damaged is worth reporting, with the files in
`~/.dframework/office/recovery`. Those files hold what you typed, so use words you don't mind sharing.

When you've finished, delete the clone in VirtualBox: right-click it, **Remove…**, then **Delete all files**. Check its name first. Only after that can you delete the
snapshot that VirtualBox made in the original for a linked clone, if you like.
