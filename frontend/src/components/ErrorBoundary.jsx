import { Component } from 'react';
import Button from './Button.jsx';
import FullPageMessage from './FullPageMessage.jsx';

/** Shows a way out instead of a blank page when a component fails to render. */
export default class ErrorBoundary extends Component {
  state = { failed: false };

  static getDerivedStateFromError() {
    return { failed: true };
  }

  render() {
    if (!this.state.failed) return this.props.children;
    return (
      <FullPageMessage title="This page stopped working">
        <p className="intro">Reload the page to continue. Your account and contacts are not affected.</p>
        <Button variant="primary" onClick={() => window.location.reload()}>
          Reload page
        </Button>
      </FullPageMessage>
    );
  }
}
