/**
 * Keeps, from relation lines such as `[11_JAVA].java/io/File.cpp -> [01_CPP].cerrno`,
 * only those that go in the direction of one edge of the structure graph.
 */
export class EdgeRelationFilter {
  public filterByDirection(relationLines: string[], sourceGroup: string, targetGroup: string): string[] {
    const source = this.normalizeGroup(sourceGroup);
    const target = this.normalizeGroup(targetGroup);
    return relationLines.filter((line) => {
      const parts = line.split('->');
      if (parts.length !== 2) {
        return false;
      }
      return this.extractEndpointGroup(parts[0]) === source && this.extractEndpointGroup(parts[1]) === target;
    });
  }

  private extractEndpointGroup(endpoint: string): string | null {
    const match = endpoint.trim().match(/^\[([^\]]+)\]\./);
    return match?.[1] ? this.normalizeGroup(match[1]) : null;
  }

  private normalizeGroup(value: string): string {
    const trimmed = value.trim();
    const bracketMatch = trimmed.match(/^_?\[([^\]]+)\]$/);
    return (bracketMatch?.[1] ?? trimmed).replace(/\.txt$/i, '').toLowerCase();
  }
}
