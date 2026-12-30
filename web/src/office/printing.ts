// Printing the pages from their PDF, so that they come out as they show.

export function printPdf(file: Blob): void {
  const url = URL.createObjectURL(file);
  const frame = document.createElement('iframe');
  frame.className = 'verba-print';
  frame.title = 'Print';
  frame.onload = () => {
    try {
      frame.contentWindow!.focus();
      frame.contentWindow!.print();
    } catch {
      window.open(url);   // some browsers only print a PDF from a tab of its own
    }
  };
  document.querySelectorAll('.verba-print').forEach((each) => each.remove());
  frame.src = url;
  document.body.append(frame);
}
