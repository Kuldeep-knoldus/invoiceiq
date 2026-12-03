import { formatAssistantAnswer } from './assistant.component';

describe('formatAssistantAnswer', () => {
  it('converts markdown bold, inline code, and bullet lists into safe HTML', () => {
    const input =
      'Summary for **Test**:\n- Total: **1** (`INR 100.00`)\n- Unsafe: <script>alert(1)</script>';
    const html = formatAssistantAnswer(input);

    expect(html).toContain('<strong>Test</strong>');
    expect(html).toContain('<ul');
    expect(html).toContain('<li>Total: <strong>1</strong> (<code');
    expect(html).toContain('&lt;script&gt;alert(1)&lt;/script&gt;');
    expect(html).not.toContain('<script>');
  });
});
